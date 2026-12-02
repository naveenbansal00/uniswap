package com.uniswap.controller;

import com.uniswap.model.User;
import com.uniswap.service.ReportService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ReportController {
  private final ReportService reports;

  public ReportController(ReportService reports) {
    this.reports = reports;
  }

  @PostMapping("/items/{id}/report")
  public String listing(
      @PathVariable Long id,
      @AuthenticationPrincipal User user,
      @RequestParam String reason,
      RedirectAttributes flash) {
    try {
      reports.listing(user, id, reason);
      flash.addFlashAttribute("notice", "Listing report sent.");
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("error", ex.getMessage());
    }
    return "redirect:/items/" + id;
  }

  @PostMapping("/trades/{id}/report")
  public String trade(
      @PathVariable Long id,
      @AuthenticationPrincipal User user,
      @RequestParam String reason,
      RedirectAttributes flash) {
    try {
      reports.trade(user, id, reason);
      flash.addFlashAttribute("notice", "Trade report sent.");
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("error", ex.getMessage());
    }
    return "redirect:/history";
  }
}
