package com.uniswap.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.uniswap.repository.UserRepository;
import java.time.*;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class RegistrationOtpTest {
  static class Time extends Clock {
    Instant now = Instant.parse("2026-11-22T00:00:00Z");

    public Instant instant() {
      return now;
    }

    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    public Clock withZone(ZoneId zone) {
      return this;
    }

    void advance(long seconds) {
      now = now.plusSeconds(seconds);
    }
  }

  static class Fixture {
    UserRepository users = mock(UserRepository.class);
    JavaMailSender mail = mock(JavaMailSender.class);
    Time time = new Time();
    String code;
    RegistrationOtpService service =
        new RegistrationOtpService(
            users, new BCryptPasswordEncoder(), mail, "sender@gmail.com", "test-secret", time);

    Fixture() {
      doAnswer(
              call -> {
                var matcher =
                    Pattern.compile("code is: ([0-9]{6})")
                        .matcher(((SimpleMailMessage) call.getArgument(0)).getText());
                assertTrue(matcher.find());
                code = matcher.group(1);
                return null;
              })
          .when(mail)
          .send(any(SimpleMailMessage.class));
      when(users.saveAndFlush(any())).thenAnswer(c -> c.getArgument(0));
    }

    void begin() {
      service.begin("browser", "Student", "student@thapar.edu", "Password123!");
    }
  }

  @Test
  void correctCodeCreatesOneAccountAndCannotBeReplayed() {
    var f = new Fixture();
    f.begin();
    verify(f.users, never()).saveAndFlush(any());
    var saved = f.service.verify("browser", f.code);
    assertEquals("student@thapar.edu", saved.getEmail());
    assertTrue(new BCryptPasswordEncoder().matches("Password123!", saved.getPassword()));
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", f.code));
    verify(f.users, times(1)).saveAndFlush(any());
  }

  @Test
  void wrongBrowserAndWrongCodesCannotCreateAccount() {
    var f = new Fixture();
    f.begin();
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("another-browser", f.code));
    for (int i = 0; i < 5; i++)
      assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", "bad"));
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", f.code));
    f.time.advance(61);
    assertThrows(IllegalArgumentException.class, () -> f.service.resend("browser"));
    verify(f.users, never()).saveAndFlush(any());
  }

  @Test
  void expiryResendCooldownAndResendLimit() {
    var f = new Fixture();
    f.begin();
    String original = f.code;
    assertThrows(IllegalArgumentException.class, () -> f.service.resend("browser"));
    f.time.advance(61);
    f.service.resend("browser");
    assertNotEquals(original, f.code);
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", original));
    f.time.advance(61);
    f.service.resend("browser");
    f.time.advance(61);
    assertThrows(IllegalArgumentException.class, () -> f.service.resend("browser"));
    f.time.advance(418);
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", f.code));
    verify(f.users, never()).saveAndFlush(any());
  }

  @Test
  void cancelCannotBypassEmailCooldown() {
    var f = new Fixture();
    f.begin();
    f.service.cancel("browser");
    assertThrows(
        IllegalArgumentException.class,
        () -> f.service.begin("new-browser", "Student", "student@thapar.edu", "Password123!"));
    assertThrows(IllegalArgumentException.class, () -> f.service.verify("browser", f.code));
  }

  @Test
  void mailFailureOrMissingConfigurationDoesNotCreateAccount() {
    var f = new Fixture();
    doThrow(new MailSendException("test outage")).when(f.mail).send(any(SimpleMailMessage.class));
    assertThrows(IllegalArgumentException.class, f::begin);
    assertThrows(IllegalArgumentException.class, () -> f.service.email("browser"));
    verify(f.users, never()).saveAndFlush(any());
    var disabled =
        new RegistrationOtpService(f.users, new BCryptPasswordEncoder(), f.mail, "", "", f.time);
    assertThrows(
        IllegalArgumentException.class,
        () -> disabled.begin("other", "Student", "another@thapar.edu", "Password123!"));
  }

  @Test
  void existingAndOutsideAccountsRejected() {
    var f = new Fixture();
    assertThrows(
        IllegalArgumentException.class,
        () -> f.service.begin("browser", "Student", "student@gmail.com", "Password123!"));
    when(f.users.existsByEmailIgnoreCase("student@thapar.edu")).thenReturn(true);
    assertThrows(IllegalArgumentException.class, f::begin);
    verifyNoInteractions(f.mail);
  }
}
