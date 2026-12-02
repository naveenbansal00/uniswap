import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import org.springframework.security.crypto.bcrypt.BCrypt;

/** Local utility. Password input travels through stdin, never command-line arguments. */
public class PasswordResetHash {
  public static void main(String[] args) throws Exception {
    var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    boolean verify = args.length > 0 && args[0].equals("--verify");
    String hash = verify ? input.readLine() : null;
    byte[] bytes = Base64.getDecoder().decode(input.readLine());
    try {
      String password = new String(bytes, StandardCharsets.UTF_8);
      if (password.length() < 8 || bytes.length > 72) {
        throw new IllegalArgumentException("Use at least 8 characters and at most 72 UTF-8 bytes.");
      }
      System.out.println(verify ? BCrypt.checkpw(password, hash) : BCrypt.hashpw(password, BCrypt.gensalt(10)));
    } finally {
      Arrays.fill(bytes, (byte) 0);
    }
  }
}
