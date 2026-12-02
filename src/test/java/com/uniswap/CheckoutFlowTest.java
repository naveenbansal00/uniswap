package com.uniswap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.uniswap.model.*;
import com.uniswap.service.*;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CheckoutFlowTest {
  @Autowired MockMvc mvc;
  @Autowired AccountService accounts;
  @Autowired MarketplaceService market;

  @Test
  void checkoutAuthenticatesAndPreservesPerListingRules() throws Exception {
    String password = "Fixture-password-438!";
    String suffix = UUID.randomUUID().toString();
    User buyer =
        accounts.register("Checkout buyer", "checkout-buyer-" + suffix + "@thapar.edu", password);
    User seller =
        accounts.register("Checkout seller", "checkout-seller-" + suffix + "@thapar.edu", password);
    Long category = market.categories().get(0).getId();
    Item available =
        market.createItem(
            seller,
            category,
            "Checkout fixture item",
            "Available",
            BigDecimal.TEN,
            ItemCondition.GOOD);
    Item own =
        market.createItem(
            buyer,
            category,
            "Checkout own item",
            "Own listing",
            BigDecimal.ONE,
            ItemCondition.FAIR);
    String item = available.getId().toString();
    String ownItem = own.getId().toString();

    mvc.perform(get("/cart")).andExpect(status().isOk());
    var session =
        (MockHttpSession)
            mvc.perform(get("/checkout").queryParam("item", item))
                .andExpect(status().is3xxRedirection())
                .andReturn()
                .getRequest()
                .getSession(false);
    mvc.perform(
            post("/login")
                .session(session)
                .with(csrf())
                .param("username", buyer.getEmail())
                .param("password", password))
        .andExpect(redirectedUrl("http://localhost/checkout?item=" + item + "&continue"));
    mvc.perform(get("/checkout").with(user(buyer)).param("item", item, ownItem))
        .andExpect(status().isOk())
        .andExpect(model().attribute("unavailable", 1));
    mvc.perform(post("/checkout").with(user(buyer)).param("item", item))
        .andExpect(status().isForbidden());
    mvc.perform(post("/checkout").with(user(buyer)).with(csrf()).param("item", item, item, ownItem))
        .andExpect(redirectedUrl("/requests"))
        .andExpect(flash().attribute("cartSentIds", item))
        .andExpect(flash().attributeExists("error"));
    assertThat(market.buyerRequests(buyer.getId()))
        .extracting(r -> r.getItem().getId())
        .containsExactly(available.getId());
    mvc.perform(post("/checkout").with(user(buyer)).with(csrf()).param("item", item))
        .andExpect(redirectedUrl("/cart"))
        .andExpect(flash().attributeExists("error"));
  }
}
