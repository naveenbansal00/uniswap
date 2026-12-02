package com.uniswap.config;

import com.uniswap.repository.UserRepository;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
public class SecurityConfig {
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  UserDetailsService userDetailsService(UserRepository users) {
    return email -> {
      if (!CollegeEmailPolicy.isAllowed(email)) {
        throw new org.springframework.security.core.userdetails.UsernameNotFoundException(
            "Use a @thapar.edu college account");
      }
      return users
          .findByEmailIgnoreCase(CollegeEmailPolicy.normalize(email))
          .orElseThrow(
              () ->
                  new org.springframework.security.core.userdetails.UsernameNotFoundException(
                      "Account not found"));
    };
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository users,
      Environment environment)
      throws Exception {
    boolean demo = environment.acceptsProfiles(Profiles.of("demo"));
    return http.authorizeHttpRequests(
            a -> {
              if (demo) {
                a.requestMatchers(HttpMethod.POST, "/login", "/logout").permitAll()
                    .requestMatchers("/register", "/register/**", "/admin", "/admin/**").denyAll()
                    .requestMatchers(HttpMethod.POST, "/**").denyAll()
                    .requestMatchers(HttpMethod.PUT, "/**").denyAll()
                    .requestMatchers(HttpMethod.PATCH, "/**").denyAll()
                    .requestMatchers(HttpMethod.DELETE, "/**").denyAll();
              }
              a.requestMatchers("/admin/manage/**")
                    .hasRole("SUPER_ADMIN")
                    .requestMatchers("/admin", "/admin/**")
                    .hasAnyRole("ADMIN", "SUPER_ADMIN")
                    .requestMatchers(
                        "/",
                        "/items",
                        "/register",
                        "/register/**",
                        "/login",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/saved",
                        "/cart",
                        "/error")
                    .permitAll()
                    .requestMatchers(HttpMethod.GET, "/items/*", "/photos/*")
                    .permitAll()
                    .anyRequest()
                    .authenticated();
            })
        .addFilterAfter(
            new AccountStatusFilter(users),
            org.springframework.security.web.authentication.AnonymousAuthenticationFilter.class)
        .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/").permitAll())
        .logout(l -> l.logoutSuccessUrl("/"))
        .build();
  }
}
