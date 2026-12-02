package com.uniswap.config;

import com.uniswap.model.Role;
import com.uniswap.model.User;
import com.uniswap.repository.UserRepository;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@Profile("!demo")
public class SuperAdminBootstrap {
  @Bean
  CommandLineRunner initializeSuperAdmin(
      Environment environment, UserRepository users, PasswordEncoder passwords) {
    return args -> {
      String email = environment.getProperty("UNISWAP_SUPER_ADMIN_EMAIL", "");
      String password = environment.getProperty("UNISWAP_SUPER_ADMIN_PASSWORD", "");
      if (email.isBlank() && password.isEmpty()) return;
      if (email.isBlank() || password.isEmpty() || !CollegeEmailPolicy.isAllowed(email))
        throw new IllegalStateException(
            "Super Admin bootstrap requires an existing college email and password.");

      User account =
          users
              .findByEmailIgnoreCase(CollegeEmailPolicy.normalize(email))
              .filter(User::isEnabled)
              .filter(user -> passwords.matches(password, user.getPassword()))
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "Super Admin bootstrap account could not be verified."));
      if (account.getRole() == Role.SUPER_ADMIN) return;
      if (users.existsByRole(Role.SUPER_ADMIN))
        throw new IllegalStateException("A Super Admin has already been provisioned.");

      account.changeRole(Role.SUPER_ADMIN);
      users.save(account);
      LoggerFactory.getLogger(SuperAdminBootstrap.class)
          .info("Provisioned Super Admin account id={}", account.getId());
    };
  }
}
