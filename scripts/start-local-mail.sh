#!/bin/bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
sender="${1:-}"
if [[ ! "$sender" =~ ^[^[:space:]@]+@[^[:space:]@]+\.[^[:space:]@]+$ ]]; then
  printf 'Usage: ./start-local-mail.sh sender@example.edu\n' >&2
  exit 2
fi

jar=target/uniswap-1.0.0.jar
database_url='jdbc:h2:file:./.local/uniswap;MODE=MySQL'
java_bin="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if [[ -z "${JAVA_HOME:-}" ]] && command -v brew >/dev/null; then
  homebrew_jdk="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home/bin/java"
  if [[ -x "$homebrew_jdk" ]]; then java_bin="$homebrew_jdk"; fi
fi
if [[ ! -r "$jar" ]] || ! "$java_bin" -version >/dev/null 2>&1; then
  printf 'Build the project with Maven and make Java 17 or newer available.\n' >&2
  exit 1
fi

export SMTP_USERNAME="$sender" SMTP_HOST="${SMTP_HOST:-smtp.gmail.com}" SMTP_PORT="${SMTP_PORT:-}"
read -r -s -p "Google app password for $SMTP_USERNAME: " SMTP_PASSWORD
printf '\n'
export SMTP_PASSWORD="${SMTP_PASSWORD// /}"
if [[ -z "$SMTP_PASSWORD" ]]; then
  printf 'Enter an app password to continue.\n' >&2
  exit 1
fi
if [[ "$SMTP_HOST" == smtp.gmail.com && ! "$SMTP_PASSWORD" =~ ^[a-zA-Z0-9]{16}$ ]]; then
  printf 'Enter the 16-character Google app password for this sender.\n' >&2
  exit 1
fi

# Authenticate before interrupting the existing preview. The probe prints only the verified port.
selected_port="$(python3 - <<'PYTHON'
import os
import smtplib
import ssl
import sys

# A Python installed by Conda or python.org may use a separate CA bundle.
mac_ca_bundle = "/etc/ssl/cert.pem"
ca_file = mac_ca_bundle if sys.platform == "darwin" and os.path.isfile(mac_ca_bundle) else None

def authenticate(host, port):
    stage = "connection"
    smtp = None
    try:
        if port == 465:
            smtp = smtplib.SMTP_SSL(host, port, timeout=8, context=context)
        else:
            smtp = smtplib.SMTP(host, port, timeout=8)
            stage = "STARTTLS"
            smtp.starttls(context=context)
        stage = "EHLO"
        status, _ = smtp.ehlo()
        if status != 250:
            return f"Port {port}, EHLO: SMTP {status}."
        stage = "authentication"
        if host == "smtp.gmail.com":
            # Use a challenge before supplying either credential.
            smtp.user = os.environ["SMTP_USERNAME"]
            smtp.password = os.environ["SMTP_PASSWORD"]
            smtp.auth("LOGIN", smtp.auth_login, initial_response_ok=False)
        else:
            smtp.login(os.environ["SMTP_USERNAME"], os.environ["SMTP_PASSWORD"])
    except smtplib.SMTPAuthenticationError:
        sys.exit(f"SMTP rejected the app password on port {port}.")
    except (OSError, smtplib.SMTPException) as error:
        return f"Port {port}, {stage}: {type(error).__name__}."
    finally:
        if smtp is not None:
            smtp.close()
    return None


host = os.environ["SMTP_HOST"]
requested_port = os.environ["SMTP_PORT"]
try:
    ports = [int(requested_port)] if requested_port else ([587, 465] if host == "smtp.gmail.com" else [587])
    if not all(1 <= port <= 65535 for port in ports):
        raise ValueError
except ValueError:
    sys.exit("SMTP_PORT must be a number from 1 to 65535.")
context = ssl.create_default_context(cafile=ca_file)
failures = []
for port in ports:
    failure = authenticate(host, port)
    if failure is None:
        print(port)
        break
    failures.append(failure)
else:
    sys.exit("\n".join(failures))
PYTHON
)"
export SMTP_PORT="$selected_port"
printf 'SMTP sender authenticated on port %s.\n' "$SMTP_PORT"

implicit_tls=false
starttls=true
if [[ "$SMTP_PORT" == 465 ]]; then
  implicit_tls=true
  starttls=false
fi

listener="$(lsof -tiTCP:8083 -sTCP:LISTEN || true)"
if [[ -n "$listener" ]]; then
  command_line="$(ps -p "$listener" -o command=)"
  running_dir="$(lsof -a -p "$listener" -d cwd -Fn | sed -n 's/^n//p')"
  if [[ "$running_dir" != "$PWD" || "$command_line" != *uniswap-1.0.0.jar* ||
    "$command_line" != *"$database_url"* ]]; then
    printf 'Another service is using port 8083. Stop that service before starting UniSwap.\n' >&2
    exit 1
  fi
  kill -TERM "$listener"
  for ((attempt = 0; attempt < 40; attempt++)); do
    if ! kill -0 "$listener" 2>/dev/null; then break; fi
    sleep 0.25
  done
fi

mail_options=(--spring.mail.properties.mail.smtp.quitwait=false)
if [[ "$SMTP_HOST" == smtp.gmail.com ]]; then
  mail_options+=(--spring.mail.properties.mail.smtp.auth.mechanisms=LOGIN)
fi

exec "$java_bin" -jar "$jar" --server.address=127.0.0.1 --server.port=8083 \
  "--spring.datasource.url=$database_url" --spring.h2.console.enabled=false \
  "--spring.mail.properties.mail.smtp.ssl.enable=$implicit_tls" \
  "--spring.mail.properties.mail.smtp.starttls.enable=$starttls" \
  "--spring.mail.properties.mail.smtp.starttls.required=$starttls" \
  "${mail_options[@]}"
