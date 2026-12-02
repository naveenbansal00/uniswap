package com.uniswap.model;

import jakarta.persistence.*;

@Entity
@Table(name = "platform_settings")
public class PlatformSettings {
  @Id private Integer id = 1;

  @Column(nullable = false, length = 110)
  private String headline = "";

  @Column(nullable = false, length = 300)
  private String description = "";

  @Column(nullable = false, length = 240)
  private String announcement = "";

  @Column(nullable = false)
  private boolean requireListingApproval;

  public PlatformSettings() {}

  public String getHeadline() {
    return headline;
  }

  public String getDescription() {
    return description;
  }

  public String getAnnouncement() {
    return announcement;
  }

  public boolean isRequireListingApproval() {
    return requireListingApproval;
  }

  public void update(
      String headline, String description, String announcement, boolean requireListingApproval) {
    this.headline = headline;
    this.description = description;
    this.announcement = announcement;
    this.requireListingApproval = requireListingApproval;
  }
}
