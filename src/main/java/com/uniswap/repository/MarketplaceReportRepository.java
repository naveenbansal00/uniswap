package com.uniswap.repository;

import com.uniswap.model.MarketplaceReport;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface MarketplaceReportRepository extends JpaRepository<MarketplaceReport, Long> {
  List<MarketplaceReport> findAllByOrderByFiledAtDesc();

  boolean existsByReporterIdAndTargetAndTargetId(
      Long reporterId, MarketplaceReport.Target target, Long targetId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from MarketplaceReport r where r.id = :id")
  Optional<MarketplaceReport> findForUpdate(Long id);
}
