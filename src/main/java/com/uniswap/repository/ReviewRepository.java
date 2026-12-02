package com.uniswap.repository;

import com.uniswap.model.Review;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, Long> {
  boolean existsByTradeId(Long tradeId);

  List<Review> findByTradeIdIn(Collection<Long> ids);

  List<Review> findByTradeSellerIdOrderByCreatedAtDesc(Long sellerId);
}
