package com.uniswap.service;

import com.uniswap.model.*;
import com.uniswap.model.MarketplaceReport.Target;
import com.uniswap.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class ReportService {
  private final MarketplaceReportRepository reports;
  private final ItemRepository items;
  private final TradeRepository trades;

  public ReportService(
      MarketplaceReportRepository reports, ItemRepository items, TradeRepository trades) {
    this.reports = reports;
    this.items = items;
    this.trades = trades;
  }

  public void listing(User reporter, Long id, String reason) {
    Item item =
        items.findById(id).orElseThrow(() -> new IllegalArgumentException("Listing not found."));
    if (item.getSeller().getId().equals(reporter.getId())
        || !item.getSeller().isEnabled()
        || item.getStatus() != ItemStatus.AVAILABLE)
      throw new IllegalArgumentException(
          "You can report an available listing from another seller.");
    file(reporter, Target.LISTING, id, reason);
  }

  public void trade(User reporter, Long id, String reason) {
    Trade trade =
        trades.findById(id).orElseThrow(() -> new IllegalArgumentException("Trade not found."));
    Long reporterId = reporter.getId();
    if (!reporterId.equals(trade.getBuyer().getId())
        && !reporterId.equals(trade.getSeller().getId()))
      throw new IllegalArgumentException("Only the participants can report this trade.");
    file(reporter, Target.TRADE, id, reason);
  }

  private void file(User reporter, Target target, Long id, String reason) {
    if (reason.isBlank() || reason.trim().length() > 500)
      throw new IllegalArgumentException("Enter a reason of 1–500 characters.");
    if (reports.existsByReporterIdAndTargetAndTargetId(reporter.getId(), target, id))
      throw new IllegalArgumentException("You already reported this item or trade.");
    try {
      reports.saveAndFlush(new MarketplaceReport(reporter, target, id, reason.trim()));
    } catch (DataIntegrityViolationException ex) {
      throw new IllegalArgumentException(
          "This report could not be filed. You can report an item or trade once.", ex);
    }
  }
}
