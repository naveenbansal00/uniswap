package com.uniswap.config;

import com.uniswap.model.*;
import com.uniswap.repository.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("demo")
public class DemoInitializer {
  private static final String DATABASE = "jdbc:h2:mem:uniswap-demo;DB_CLOSE_DELAY=-1;MODE=MySQL";

  @Bean
  static BeanFactoryPostProcessor requireIsolatedDemoDatabase(Environment environment) {
    return factory -> {
      if (!DATABASE.equals(environment.getProperty("spring.datasource.url"))
          || environment.containsProperty("spring.datasource.jndi-name")
          || environment.containsProperty("spring.datasource.hikari.jdbc-url")) {
        throw new IllegalStateException("Use the demo profile's isolated, in-memory database.");
      }
    };
  }

  @Bean
  CommandLineRunner seedPublicDemo(
      @Value("${UNISWAP_DEMO_PASSWORD:}") String password,
      UserRepository users,
      CategoryRepository categories,
      ItemRepository items,
      PurchaseRequestRepository requests,
      TradeRepository trades,
      PasswordEncoder encoder) {
    return args -> {
      if (users.count() != 0) {
        throw new IllegalStateException("The public demo requires its own empty, in-memory database.");
      }
      if (password.isBlank()) {
        throw new IllegalStateException("Set UNISWAP_DEMO_PASSWORD for the public demo.");
      }

      User buyer = users.save(new User("Demo Student", "demo@thapar.edu", encoder.encode(password), Role.STUDENT));
      User seller = users.save(new User("Sample Seller", "sample-seller@thapar.edu",
          encoder.encode(java.util.UUID.randomUUID().toString()), Role.STUDENT));
      Category books = category(categories, "Books");
      Category electronics = category(categories, "Electronics");
      Item book = new Item(seller, books, "Data structures textbook",
          "Fictional demo listing. Includes practice exercises.", BigDecimal.valueOf(350), ItemCondition.GOOD);
      Item calculator = new Item(seller, electronics, "Scientific calculator",
          "Fictional demo listing. Suitable for engineering coursework.", BigDecimal.valueOf(600), ItemCondition.LIKE_NEW);
      Item lamp = new Item(seller, electronics, "Desk lamp",
          "Fictional completed trade in the demo history.", BigDecimal.valueOf(450), ItemCondition.GOOD);
      lamp.markSold();
      items.saveAll(List.of(book, calculator, lamp));
      PurchaseRequest completed = new PurchaseRequest(lamp, buyer, "Sample purchase request");
      completed.setStatus(RequestStatus.ACCEPTED);
      trades.save(new Trade(requests.save(completed)));
    };
  }

  private Category category(CategoryRepository categories, String name) {
    return categories.findAll().stream().filter(category -> category.getName().equals(name))
        .findFirst().orElseGet(() -> categories.save(new Category(name)));
  }
}
