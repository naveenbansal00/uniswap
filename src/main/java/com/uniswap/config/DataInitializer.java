package com.uniswap.config;

import com.uniswap.model.Category;
import com.uniswap.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.*;

@Configuration
public class DataInitializer {
  @Bean
  @org.springframework.core.annotation.Order(0)
  CommandLineRunner seedCategories(CategoryRepository categories) {
    return args -> {
      if (categories.count() == 0)
        categories.saveAll(
            java.util.List.of(
                new Category("Books"),
                new Category("Electronics"),
                new Category("Furniture"),
                new Category("Academic supplies"),
                new Category("Clothing"),
                new Category("Other")));
    };
  }
}
