package com.uniswap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.uniswap.repository.UserRepository;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties = {
      "spring.mail.username=sender@gmail.com",
      "spring.mail.password=test-secret",
      "app.notifications.enabled=false"
    })
@AutoConfigureMockMvc
class RegistrationOtpFlowTest {
  @Autowired MockMvc mvc;
  @Autowired UserRepository users;
  @MockBean JavaMailSender mail;

  @Test
  void browserRegistrationRequiresCorrectEmailCode() throws Exception {
    String email = "otp-" + UUID.randomUUID() + "@thapar.edu";
    MockHttpSession session = new MockHttpSession();
    mvc.perform(
            post("/register")
                .session(session)
                .with(csrf())
                .param("name", "OTP student")
                .param("email", email)
                .param("password", "Password123!")
                .param("confirmPassword", "Password123!"))
        .andExpect(redirectedUrl("/register/verify"));
    assertFalse(users.existsByEmailIgnoreCase(email));
    var capture = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
    verify(mail).send(capture.capture());
    assertEquals(email, capture.getValue().getTo()[0]);
    var match = Pattern.compile("code is: ([0-9]{6})").matcher(capture.getValue().getText());
    assertTrue(match.find());
    String code = match.group(1);
    mvc.perform(get("/register/verify").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("verify-registration"));
    mvc.perform(post("/register/verify").session(session).param("code", code))
        .andExpect(status().isForbidden());
    mvc.perform(post("/register/verify").with(csrf()).param("code", code))
        .andExpect(redirectedUrl("/register/verify"));
    assertFalse(users.existsByEmailIgnoreCase(email));
    mvc.perform(post("/register/resend").session(session).with(csrf()))
        .andExpect(flash().attributeExists("error"));
    mvc.perform(post("/register/verify").session(session).with(csrf()).param("code", "wrong"))
        .andExpect(flash().attributeExists("error"));
    mvc.perform(post("/register/verify").session(session).with(csrf()).param("code", code))
        .andExpect(redirectedUrl("/login"));
    assertTrue(users.existsByEmailIgnoreCase(email));
    assertTrue(session.isInvalid());
    mvc.perform(
            post("/login").with(csrf()).param("username", email).param("password", "Password123!"))
        .andExpect(redirectedUrl("/"));
  }
}
