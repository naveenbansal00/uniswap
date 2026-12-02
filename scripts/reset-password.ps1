param([string]$Email)
$ErrorActionPreference='Stop'
if(!$Email){$Email=Read-Host 'Registered college email to reset'}
$Email=$Email.Trim().ToLowerInvariant()
if($Email.Length -gt 160 -or $Email -notmatch '^[a-z0-9._+%\-]+@thapar\.edu$'){throw 'Enter a registered @thapar.edu email address.'}
& (Join-Path $PSScriptRoot 'start-mysql.ps1')
$local=Join-Path (Split-Path -Parent $PSScriptRoot) '.local'
$cfg=Get-Content (Join-Path $local 'mysql.json') -Raw | ConvertFrom-Json

function Invoke-PrivateProcess([string]$Executable,[string]$Arguments,[string]$InputText) {
 $info=New-Object Diagnostics.ProcessStartInfo
 $info.FileName=$Executable;$info.Arguments=$Arguments
 $info.UseShellExecute=$false;$info.CreateNoWindow=$true
 $info.RedirectStandardInput=$true;$info.RedirectStandardOutput=$true;$info.RedirectStandardError=$true
 $process=New-Object Diagnostics.Process
 $process.StartInfo=$info
 try {
  $null=$process.Start()
  $process.StandardInput.WriteLine($InputText)
  $process.StandardInput.Close()
  $output=$process.StandardOutput.ReadToEnd()
  $errorText=$process.StandardError.ReadToEnd()
  $process.WaitForExit()
  if($process.ExitCode -ne 0){throw 'A reset step failed. No password or credentials have been printed. Check that MySQL and Java are available.'}
  return $output.Trim()
 } finally {$process.Dispose()}
}

$mysql=Join-Path $cfg.base 'bin\mysql.exe'
$sqlArguments="--defaults-extra-file=`"$local\root.ini`" --database=campusexchange --batch --skip-column-names"
$exists=Invoke-PrivateProcess $mysql $sqlArguments "SELECT COUNT(*) FROM users WHERE email='$Email';"
if($exists -ne '1'){throw 'That account was not found in the local database.'}

$java=if($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"}else{
 $jdk=Get-ChildItem 'C:\Program Files\Java\jdk*' -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending | Select-Object -First 1
 if($jdk){Join-Path $jdk.FullName 'bin\java.exe'}else{'java'}
}
$jar=Join-Path (Split-Path -Parent $PSScriptRoot) 'target/uniswap-1.0.0.jar'
$toolDir=Join-Path $local 'password-reset-tools'
New-Item -ItemType Directory -Force $toolDir | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive=[IO.Compression.ZipFile]::OpenRead($jar)
try {
 $dependencies=@($archive.Entries | Where-Object {$_.FullName -match '^BOOT-INF/lib/(spring-security-crypto|spring-jcl)-[^/]+\.jar$'})
 if($dependencies.Count -ne 2){throw 'Password hashing dependencies were not found in the app JAR.'}
 $classpath=@()
 foreach($entry in $dependencies){
  $destination=Join-Path $toolDir $entry.Name
  [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$destination,$true)
  $classpath+=$destination
 }
} finally {$archive.Dispose()}

Write-Output "Resetting the password for $Email. Your role and profile information will be preserved."
$first=Read-Host 'New password (at least 8 characters)' -AsSecureString
$second=Read-Host 'Confirm new password' -AsSecureString
$firstPointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($first)
$secondPointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($second)
try {
 $plain=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($firstPointer)
 $confirmation=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($secondPointer)
 if($plain -cne $confirmation){throw 'Passwords do not match. Nothing was changed.'}
 if($plain.Length -lt 8 -or [Text.Encoding]::UTF8.GetByteCount($plain) -gt 72){throw 'Use at least 8 characters and at most 72 UTF-8 bytes. Nothing was changed.'}
 $encoded=[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($plain))
 $helper=Join-Path $PSScriptRoot 'tools\PasswordResetHash.java'
 $javaArguments="--class-path `"$($classpath -join ';')`" `"$helper`""
 $hash=Invoke-PrivateProcess $java $javaArguments $encoded
 if($hash -notmatch '^\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}$'){throw 'Password hashing did not complete. Nothing was changed.'}
 $changed=Invoke-PrivateProcess $mysql $sqlArguments "UPDATE users SET password_hash='$hash' WHERE email='$Email'; SELECT ROW_COUNT();"
 if($changed -ne '1'){throw 'Password update was not confirmed.'}
 Write-Output 'Password reset successfully. Sign out of the app, then sign in with your new password.'
} finally {
 [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($firstPointer)
 [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($secondPointer)
 $plain=$null;$confirmation=$null;$encoded=$null;$hash=$null
}
