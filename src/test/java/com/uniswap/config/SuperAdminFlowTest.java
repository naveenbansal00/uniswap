package com.uniswap.config;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.uniswap.model.*;
import com.uniswap.repository.*;
import com.uniswap.service.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties =
        "spring.datasource.url=${UNISWAP_ADMIN_TEST_DB_URL:jdbc:h2:mem:uniswap-admin-test;DB_CLOSE_DELAY=-1;MODE=MySQL}")
@AutoConfigureMockMvc
class SuperAdminFlowTest {
  private static final String FIXTURE_PASSWORD = "Fixture-password-482!";
  @Autowired MockMvc mvc;
  @Autowired AccountService accounts;
  @Autowired MarketplaceService market;
  @Autowired ItemRepository items;
  @Autowired UserRepository users;
  @Autowired PlatformSettingsRepository settings;
  @Autowired MarketplaceReportRepository reports;
  @Autowired PasswordEncoder encoder;

  @Test
  void protectedOperationsModerationAndReporting() throws Exception {
    User owner = accounts.register("Owner", "owner-admin-test@thapar.edu", FIXTURE_PASSWORD);
    User seller = accounts.register("Seller", "seller-admin-test@thapar.edu", FIXTURE_PASSWORD);
    User buyer = accounts.register("Buyer", "buyer-admin-test@thapar.edu", FIXTURE_PASSWORD);
    User observer =
        accounts.register("Observer", "observer-admin-test@thapar.edu", FIXTURE_PASSWORD);
    User moderator =
        users.save(
            new User(
                "Moderator",
                "moderator-admin-test@thapar.edu",
                encoder.encode(FIXTURE_PASSWORD),
                Role.ADMIN));

    var bootstrap = new SuperAdminBootstrap();
    var wrong =
        bootstrap.initializeSuperAdmin(
            new MockEnvironment()
                .withProperty("UNISWAP_SUPER_ADMIN_EMAIL", owner.getEmail())
                .withProperty("UNISWAP_SUPER_ADMIN_PASSWORD", "wrong"),
            users,
            encoder);
    assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> wrong.run());
    var configured =
        bootstrap.initializeSuperAdmin(
            new MockEnvironment()
                .withProperty("UNISWAP_SUPER_ADMIN_EMAIL", owner.getEmail())
                .withProperty("UNISWAP_SUPER_ADMIN_PASSWORD", FIXTURE_PASSWORD),
            users,
            encoder);
    configured.run();
    configured.run();
    User superAdmin = users.findById(owner.getId()).orElseThrow();
    assertThat(superAdmin.getRole()).isEqualTo(Role.SUPER_ADMIN);

    mvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
    mvc.perform(get("/admin").with(user(buyer))).andExpect(status().isForbidden());
    mvc.perform(get("/admin").with(user(moderator)))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("Reports &amp; disputes"))));

    mvc.perform(post("/admin/manage/platform").with(user(moderator)).with(csrf()))
        .andExpect(status().isForbidden());
    mvc.perform(post("/admin/manage/platform").with(user(superAdmin)))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/admin/manage/users/" + buyer.getId() + "/role")
                .with(user(buyer))
                .with(csrf())
                .param("role", "SUPER_ADMIN"))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/admin/manage/users/" + buyer.getId() + "/role")
                .with(user(superAdmin))
                .with(csrf())
                .param("role", "SUPER_ADMIN"))
        .andExpect(flash().attributeExists("error"));
    assertThat(users.findById(buyer.getId()).orElseThrow().getRole()).isEqualTo(Role.STUDENT);

    var buyerSession =
        (MockHttpSession)
            mvc.perform(
                    post("/login")
                        .with(csrf())
                        .param("username", buyer.getEmail())
                        .param("password", FIXTURE_PASSWORD))
                .andExpect(redirectedUrl("/"))
                .andReturn()
                .getRequest()
                .getSession(false);
    mvc.perform(
            post("/admin/manage/users/" + buyer.getId() + "/role")
                .with(user(superAdmin))
                .with(csrf())
                .param("role", "ADMIN"))
        .andExpect(redirectedUrl("/admin#accounts"));
    mvc.perform(get("/profile").session(buyerSession))
        .andExpect(redirectedUrl("/login?roleChanged"));
    mvc.perform(
            post("/admin/manage/users/" + buyer.getId() + "/role")
                .with(user(superAdmin))
                .with(csrf())
                .param("role", "STUDENT"))
        .andExpect(redirectedUrl("/admin#accounts"));

    mvc.perform(
            post("/admin/manage/platform")
                .with(user(superAdmin))
                .with(csrf())
                .param("headline", "Thapar exchange")
                .param("description", "Find campus essentials")
                .param("announcement", "Campus reuse week")
                .param("requireApproval", "true"))
        .andExpect(redirectedUrl("/admin#platform"));
    assertThat(settings.findById(1).orElseThrow().isRequireListingApproval()).isTrue();
    Long categoryId = market.categories().get(0).getId();
    Item listing =
        market.createItem(
            seller,
            categoryId,
            "Moderation fixture",
            "Listing description",
            new BigDecimal("75"),
            ItemCondition.GOOD);
    String itemUrl = "/items/" + listing.getId();
    assertThat(listing.getStatus()).isEqualTo(ItemStatus.PENDING);
    assertThat(market.search("Moderation fixture", null)).isEmpty();
    mvc.perform(get(itemUrl)).andExpect(status().isNotFound());
    mvc.perform(get(itemUrl).with(user(seller))).andExpect(status().isOk());

    byte[] png =
        java.util.Base64.getDecoder()
            .decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2XcAAAAASUVORK5CYII=");
    mvc.perform(
            multipart(itemUrl + "/photo")
                .file(new MockMultipartFile("photo", "fixture.png", "image/png", png))
                .with(user(seller))
                .with(csrf()))
        .andExpect(flash().attribute("notice", "Photo saved."));
    String photoUrl = "/photos/" + listing.getId();
    mvc.perform(get(photoUrl).with(user(buyer))).andExpect(status().isNotFound());
    mvc.perform(get(photoUrl).with(user(seller))).andExpect(status().isOk());

    mvc.perform(
            post("/admin/manage" + itemUrl + "/edit")
                .with(user(superAdmin))
                .with(csrf())
                .param("categoryId", categoryId.toString())
                .param("title", "Reviewed fixture")
                .param("description", "Edited")
                .param("price", "80")
                .param("condition", "LIKE_NEW"))
        .andExpect(redirectedUrl("/admin#listings"));
    mvc.perform(
            post("/admin/manage" + itemUrl + "/review")
                .with(user(superAdmin))
                .with(csrf())
                .param("approve", "true"))
        .andExpect(redirectedUrl("/admin#listings"));
    assertThat(items.findById(listing.getId()).orElseThrow().getStatus())
        .isEqualTo(ItemStatus.AVAILABLE);
    mvc.perform(get(photoUrl)).andExpect(status().isOk());
    mvc.perform(get("/items").param("q", "Reviewed fixture"))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Reviewed fixture")));

    mvc.perform(
            post(itemUrl + "/report")
                .with(user(buyer))
                .with(csrf())
                .param("reason", "Check listing"))
        .andExpect(flash().attributeExists("notice"));
    mvc.perform(
            post(itemUrl + "/report").with(user(buyer)).with(csrf()).param("reason", "Duplicate"))
        .andExpect(flash().attributeExists("error"));
    MarketplaceReport report = reports.findAllByOrderByFiledAtDesc().get(0);
    mvc.perform(
            post("/admin/manage/reports/" + report.getId() + "/resolve")
                .with(user(superAdmin))
                .with(csrf())
                .param("resolution", "Reviewed the listing"))
        .andExpect(redirectedUrl("/admin#reports"));
    assertThat(reports.findById(report.getId()).orElseThrow().getResolution())
        .isEqualTo("Reviewed the listing");

    market.requestItem(listing.getId(), buyer, "Interested");
    market.accept(market.buyerRequests(buyer.getId()).get(0).getId(), seller);
    Long tradeId = market.history(buyer.getId()).get(0).getId();
    mvc.perform(
            post("/trades/" + tradeId + "/report")
                .with(user(observer))
                .with(csrf())
                .param("reason", "Not a participant"))
        .andExpect(flash().attributeExists("error"));
    mvc.perform(
            post("/trades/" + tradeId + "/report")
                .with(user(buyer))
                .with(csrf())
                .param("reason", "Pickup issue"))
        .andExpect(flash().attributeExists("notice"));
    mvc.perform(get("/admin").with(user(superAdmin)))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("Pickup issue")));
    mvc.perform(get("/saved")).andExpect(status().isOk());
  }
}
