package com.uniswap.model;

public enum ItemCondition {
  NEW("New"),
  LIKE_NEW("Like new"),
  GOOD("Good"),
  FAIR("Fair");

  private final String label;

  ItemCondition(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
