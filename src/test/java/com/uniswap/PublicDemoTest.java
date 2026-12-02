package com.uniswap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.uniswap.model.Role;
import com.uniswap.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "UNISWAP_DEMO_PASSWORD=DemoTestFixture2026!")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class PublicDemoTest {
  @Autowired MockMvc mvc;
  @Autowired UserRepository users;

  @Test
  void demoAccountCanReadFictionalDataButCannotWriteOrAdminister() throws Exception {
    assertThat(users.findAll()).allMatch(user -> user.getRole() == Role.STUDENT);
    mvc.perform(get("/")).andExpect(status().isOk());
    mvc.perform(get("/register")).andExpect(status().is3xxRedirection());
    var signedIn =
        mvc.perform(
                post("/login")
                    .with(csrf())
                    .param("username", "demo@thapar.edu")
                    .param("password", "DemoTestFixture2026!"))
            .andExpect(redirectedUrl("/"))
            .andReturn();
    var session = (MockHttpSession) signedIn.getRequest().getSession(false);
    mvc.perform(get("/history").session(session)).andExpect(status().isOk());
    mvc.perform(get("/admin").session(session)).andExpect(status().isForbidden());
    mvc.perform(get("/register").session(session)).andExpect(status().isForbidden());
    mvc.perform(post("/profile").session(session).with(csrf())).andExpect(status().isForbidden());
    mvc.perform(post("/checkout").session(session).with(csrf())).andExpect(status().isForbidden());
  }
}
