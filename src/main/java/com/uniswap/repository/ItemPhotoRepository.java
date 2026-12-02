package com.uniswap.repository;

import com.uniswap.model.ItemPhoto;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ItemPhotoRepository extends JpaRepository<ItemPhoto, Long> {
  boolean existsByItemId(Long itemId);

  Optional<ItemPhoto> findByItemId(Long itemId);

  @Query(
      "select p.item.id from ItemPhoto p where p.item.seller.enabled=true and"
          + " (p.item.status=com.uniswap.model.ItemStatus.AVAILABLE or"
          + " p.item.status=com.uniswap.model.ItemStatus.SOLD)")
  List<Long> visibleItemIds();
}
