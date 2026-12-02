package com.uniswap.model;

public enum ItemStatus {
  AVAILABLE("Available"),
  SOLD("Sold"),
  WITHDRAWN("Withdrawn"),
  PENDING("Awaiting approval");

  private final String label;

  ItemStatus(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
