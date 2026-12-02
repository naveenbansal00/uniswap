package com.uniswap.repository;

import com.uniswap.model.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select u from User u where u.id = :id")
  Optional<User> findForUpdate(Long id);

  Optional<User> findByEmailIgnoreCase(String email);

  boolean existsByRole(com.uniswap.model.Role role);

  boolean existsByEmailIgnoreCase(String email);
}
