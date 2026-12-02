package com.uniswap.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "marketplace_reports",
    uniqueConstraints =
        @UniqueConstraint(columnNames = {"reporter_id", "target_type", "target_id"}))
public class MarketplaceReport {
  public enum Target {
    LISTING,
    TRADE
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(optional = false)
  @JoinColumn(name = "reporter_id")
  private User reporter;

  @Enumerated(EnumType.STRING)
  @Column(name = "target_type", nullable = false, length = 16)
  private Target target;

  @Column(name = "target_id", nullable = false)
  private Long targetId;

  @Column(nullable = false, length = 500)
  private String reason;

  @Column(nullable = false)
  private Instant filedAt = Instant.now();

  private Instant resolvedAt;

  @Column(length = 500)
  private String resolution;

  protected MarketplaceReport() {}

  public MarketplaceReport(User reporter, Target target, Long targetId, String reason) {
    this.reporter = reporter;
    this.target = target;
    this.targetId = targetId;
    this.reason = reason;
  }

  public Long getId() {
    return id;
  }

  public User getReporter() {
    return reporter;
  }

  public Target getTarget() {
    return target;
  }

  public Long getTargetId() {
    return targetId;
  }

  public String getReason() {
    return reason;
  }

  public Instant getFiledAt() {
    return filedAt;
  }

  public Instant getResolvedAt() {
    return resolvedAt;
  }

  public String getResolution() {
    return resolution;
  }

  public void resolve(String resolution) {
    if (resolvedAt != null) throw new IllegalArgumentException("This report is already resolved.");
    this.resolution = resolution;
    this.resolvedAt = Instant.now();
  }
}
