package com.uniswap.service;

import com.uniswap.config.CollegeEmailPolicy;
import com.uniswap.model.*;
import com.uniswap.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Pending signups are session-bound and expire in memory. No raw password or OTP is retained. */
@Service
public class RegistrationOtpService {
  private static final Duration LIFETIME = Duration.ofMinutes(10);
  private final Map<String, Pending> pending = new HashMap<>();
  private final Map<String, Instant> emailCooldown = new HashMap<>();
  private final SecureRandom random = new SecureRandom();
  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final JavaMailSender mail;
  private final String sender;
  private final String smtpPassword;
  private final Clock clock;

  @org.springframework.beans.factory.annotation.Autowired
  public RegistrationOtpService(
      UserRepository users,
      PasswordEncoder encoder,
      JavaMailSender mail,
      @Value("${spring.mail.username:}") String sender,
      @Value("${spring.mail.password:}") String smtpPassword) {
    this(users, encoder, mail, sender, smtpPassword, Clock.systemUTC());
  }

  RegistrationOtpService(
      UserRepository users,
      PasswordEncoder encoder,
      JavaMailSender mail,
      String sender,
      String smtpPassword,
      Clock clock) {
    this.users = users;
    this.encoder = encoder;
    this.mail = mail;
    this.sender = sender;
    this.smtpPassword = smtpPassword;
    this.clock = clock;
  }

  public synchronized void begin(String session, String name, String email, String password) {
    cleanup();
    String normalized = CollegeEmailPolicy.normalize(email);
    if (!CollegeEmailPolicy.isAllowed(normalized))
      throw new IllegalArgumentException("Use your college email ending in @thapar.edu.");
    if (name == null || name.isBlank() || name.trim().length() > 100 || normalized.length() > 160)
      throw new IllegalArgumentException("Enter a valid name and college email.");
    if (password == null
        || password.length() < 8
        || password.getBytes(StandardCharsets.UTF_8).length > 72)
      throw new IllegalArgumentException(
          "Use at least 8 characters and at most 72 UTF-8 bytes for your password.");
    if (users.existsByEmailIgnoreCase(normalized))
      throw new IllegalArgumentException(
          "An account with that email already exists. Please sign in.");
    Instant now = clock.instant();
    Pending previous = pending.get(session);
    if (previous != null)
      throw new IllegalArgumentException(
          "You already requested a code. Verify it, resend it, or cancel this registration first.");
    if (emailCooldown.containsKey(normalized) && now.isBefore(emailCooldown.get(normalized)))
      throw new IllegalArgumentException(
          "A code was recently requested for this address. Please wait before trying again.");
    if (pending.values().stream().anyMatch(p -> p.email.equals(normalized)))
      throw new IllegalArgumentException(
          "A verification for this address is already pending. Use the browser where you requested"
              + " the code or wait 10 minutes.");
    if (pending.size() >= 1000 || emailCooldown.size() >= 5000)
      throw new IllegalArgumentException("Registration is busy. Please try again later.");
    Pending signup =
        new Pending(name.trim(), normalized, encoder.encode(password), now.plus(LIFETIME));
    issue(signup, now);
    pending.put(session, signup);
  }

  public synchronized String email(String session) {
    return active(session).email;
  }

  public synchronized void resend(String session) {
    Pending signup = active(session);
    Instant now = clock.instant();
    if (signup.attempts >= 5)
      throw new IllegalArgumentException(
          "Too many incorrect attempts. Wait for this registration to expire before starting"
              + " again.");
    if (signup.sends >= 3)
      throw new IllegalArgumentException(
          "You have reached the resend limit. Start again after this registration expires.");
    if (now.isBefore(signup.nextSend))
      throw new IllegalArgumentException("Please wait 60 seconds between code requests.");
    issue(signup, now);
  }

  public synchronized User verify(String session, String code) {
    Pending signup = active(session);
    if (signup.attempts >= 5)
      throw new IllegalArgumentException(
          "Too many incorrect attempts. Wait for this registration to expire before starting"
              + " again.");
    signup.attempts++;
    if (code == null
        || !code.matches("[0-9]{6}")
        || !MessageDigest.isEqual(signup.digest, digest(signup.salt, code))) {
      throw new IllegalArgumentException(
          signup.attempts >= 5
              ? "Too many incorrect attempts. Wait 10 minutes before trying registration again."
              : "That code is incorrect. Please check the latest email and try again.");
    }
    if (users.existsByEmailIgnoreCase(signup.email)) {
      pending.remove(session);
      throw new IllegalArgumentException("This account already exists. Please sign in.");
    }
    User created =
        users.saveAndFlush(new User(signup.name, signup.email, signup.passwordHash, Role.STUDENT));
    pending.remove(session);
    return created;
  }

  public synchronized void cancel(String session) {
    Pending signup = pending.remove(session);
    if (signup != null) emailCooldown.put(signup.email, signup.expires);
  }

  @Scheduled(fixedDelay = 60000)
  public synchronized void cleanup() {
    Instant now = clock.instant();
    pending.values().removeIf(p -> !now.isBefore(p.expires));
    emailCooldown.values().removeIf(until -> !now.isBefore(until));
  }

  private Pending active(String session) {
    cleanup();
    Pending signup = pending.get(session);
    if (signup == null)
      throw new IllegalArgumentException(
          "Your registration code has expired or no registration is pending. Start registration"
              + " again.");
    return signup;
  }

  private void issue(Pending signup, Instant now) {
    if (sender.isBlank() || smtpPassword.isBlank())
      throw new IllegalArgumentException(
          "Email verification is temporarily unavailable. Ask the administrator to configure the"
              + " email sender.");
    String code;
    do {
      code = String.format(Locale.ROOT, "%06d", random.nextInt(1000000));
    } while (signup.digest != null
        && MessageDigest.isEqual(signup.digest, digest(signup.salt, code)));
    byte[] salt = new byte[32];
    random.nextBytes(salt);
    // Throttle even failed delivery attempts. Never expose the code in responses or logs.
    signup.nextSend = now.plusSeconds(60);
    signup.sends++;
    emailCooldown.put(signup.email, signup.nextSend);
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(sender);
    message.setTo(signup.email);
    message.setSubject("UniSwap registration verification code");
    message.setText(
        "Your UniSwap registration code is: "
            + code
            + "\n\n"
            + "Enter this code in the same browser to create your account. This registration"
            + " expires 10 minutes after the first code request. Use only the latest code.\n\n"
            + "If you did not request this, ignore this email. Do not share this code.");
    try {
      mail.send(message);
    } catch (MailException ex) {
      throw new IllegalArgumentException(
          "We could not send the verification email. Please wait 60 seconds and try again, or"
              + " contact the administrator.");
    }
    signup.salt = salt;
    signup.digest = digest(salt, code);
  }

  private byte[] digest(byte[] salt, String code) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      digest.update(salt);
      return digest.digest(code.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 unavailable", ex);
    }
  }

  private static final class Pending {
    final String name, email, passwordHash;
    final Instant expires;
    byte[] salt, digest;
    int attempts, sends;
    Instant nextSend;

    Pending(String name, String email, String passwordHash, Instant expires) {
      this.name = name;
      this.email = email;
      this.passwordHash = passwordHash;
      this.expires = expires;
    }
  }
}
