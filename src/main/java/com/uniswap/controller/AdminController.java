package com.uniswap.controller;

import com.uniswap.model.*;
import com.uniswap.service.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {
  private final AdminService admin;
  private final MarketplaceService market;
  private final PlatformService platform;

  public AdminController(AdminService admin, MarketplaceService market, PlatformService platform) {
    this.admin = admin;
    this.market = market;
    this.platform = platform;
  }

  @GetMapping
  public String dashboard(Authentication auth, Model model) {
    var users = admin.users();
    var items = admin.listings();
    boolean owner =
        auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    model.addAttribute("users", users);
    model.addAttribute("items", items);
    model.addAttribute("categories", market.categories());
    model.addAttribute("owner", owner);
    var metrics = new LinkedHashMap<String, Number>();
    metrics.put("Registered accounts", users.size());
    metrics.put("Enabled accounts", users.stream().filter(User::isEnabled).count());
    metrics.put("Listings", items.size());
    if (owner) {
      var operations = admin.operations();
      metrics.put(
          "Awaiting approval",
          items.stream().filter(i -> i.getStatus() == ItemStatus.PENDING).count());
      metrics.put("Purchase requests", operations.requests().size());
      metrics.put("Completed trades", operations.trades().size());
      metrics.put(
          "Reported listings",
          operations.reports().stream()
              .filter(
                  r ->
                      r.getTarget() == MarketplaceReport.Target.LISTING
                          && r.getResolvedAt() == null)
              .map(MarketplaceReport::getTargetId)
              .distinct()
              .count());
      var requestCounts = new LinkedHashMap<String, Long>();
      for (var status : RequestStatus.values()) requestCounts.put(status.name(), 0L);
      var activity = new ArrayList<Activity>();
      items.forEach(
          i -> activity.add(new Activity(i.getListedAt(), "Listing submitted", i.getTitle())));
      operations
          .requests()
          .forEach(
              r -> {
                requestCounts.merge(r.getStatus().name(), 1L, Long::sum);
                activity.add(
                    new Activity(r.getRequestedAt(), "Request submitted", r.getItem().getTitle()));
              });
      operations
          .trades()
          .forEach(
              t ->
                  activity.add(
                      new Activity(t.getCompletedAt(), "Trade completed", t.getItem().getTitle())));
      operations
          .reports()
          .forEach(
              r ->
                  activity.add(
                      new Activity(
                          r.getFiledAt(),
                          "Report filed",
                          r.getTarget().name() + " #" + r.getTargetId())));
      model.addAttribute("requestCounts", requestCounts);
      model.addAttribute("requestMaximum", Math.max(1, operations.requests().size()));
      model.addAttribute(
          "activity",
          activity.stream()
              .sorted(Comparator.comparing(Activity::time).reversed())
              .limit(8)
              .toList());
      model.addAttribute("operations", operations);
      model.addAttribute("settings", platform.settings());
      model.addAttribute("conditions", ItemCondition.values());
      var listingCounts = new HashMap<Long, Long>();
      var tradeCounts = new HashMap<Long, Long>();
      items.forEach(i -> listingCounts.merge(i.getSeller().getId(), 1L, Long::sum));
      operations
          .trades()
          .forEach(
              t -> {
                tradeCounts.merge(t.getSeller().getId(), 1L, Long::sum);
                tradeCounts.merge(t.getBuyer().getId(), 1L, Long::sum);
              });
      model.addAttribute("listingCounts", listingCounts);
      model.addAttribute("tradeCounts", tradeCounts);
    }
    model.addAttribute("metrics", metrics);
    return "admin";
  }

  public record Activity(Instant time, String label, String subject) {}

  @PostMapping("/manage/users/{id}/role")
  public String role(@PathVariable Long id, @RequestParam Role role, RedirectAttributes flash) {
    admin.changeRole(id, role);
    return updated(flash, "Account role updated.", "accounts");
  }

  @PostMapping("/manage/items/{id}/review")
  public String review(
      @PathVariable Long id, @RequestParam boolean approve, RedirectAttributes flash) {
    admin.reviewListing(id, approve);
    return updated(flash, approve ? "Listing approved." : "Listing rejected.", "listings");
  }

  @PostMapping("/manage/items/{id}/edit")
  public String edit(
      @PathVariable Long id,
      @RequestParam Long categoryId,
      @RequestParam String title,
      @RequestParam String description,
      @RequestParam BigDecimal price,
      @RequestParam ItemCondition condition,
      RedirectAttributes flash) {
    admin.editListing(id, categoryId, title, description, price, condition);
    return updated(flash, "Listing updated.", "listings");
  }

  @PostMapping("/manage/categories/{id}/rename")
  public String rename(@PathVariable Long id, @RequestParam String name, RedirectAttributes flash) {
    admin.renameCategory(id, name);
    return updated(flash, "Category renamed.", "categories");
  }

  @PostMapping("/manage/platform")
  public String platform(
      @RequestParam String headline,
      @RequestParam String description,
      @RequestParam String announcement,
      @RequestParam(defaultValue = "false") boolean requireApproval,
      RedirectAttributes flash) {
    admin.updatePlatform(headline, description, announcement, requireApproval);
    return updated(flash, "Marketplace settings saved.", "platform");
  }

  @PostMapping("/manage/reports/{id}/resolve")
  public String resolve(
      @PathVariable Long id, @RequestParam String resolution, RedirectAttributes flash) {
    admin.resolveReport(id, resolution);
    return updated(flash, "Report resolved.", "reports");
  }

  private String updated(RedirectAttributes flash, String notice, String section) {
    flash.addFlashAttribute("notice", notice);
    return "redirect:/admin#" + section;
  }

  @PostMapping("/items/{id}/remove")
  public String remove(@PathVariable Long id, RedirectAttributes flash) {
    admin.removeListing(id);
    flash.addFlashAttribute("notice", "Listing removed and pending requests rejected.");
    return "redirect:/admin";
  }

  @PostMapping("/categories")
  public String add(@RequestParam String name, RedirectAttributes flash) {
    admin.addCategory(name);
    flash.addFlashAttribute("notice", "Category added.");
    return "redirect:/admin";
  }

  @PostMapping("/categories/{id}/delete")
  public String delete(@PathVariable Long id, RedirectAttributes flash) {
    admin.deleteCategory(id);
    flash.addFlashAttribute("notice", "Category deleted.");
    return "redirect:/admin";
  }

  @PostMapping("/users/{id}/status")
  public String status(
      @PathVariable Long id, @RequestParam boolean enabled, RedirectAttributes flash) {
    admin.setAccountEnabled(id, enabled);
    flash.addFlashAttribute(
        "notice",
        enabled
            ? "Account restored."
            : "Account suspended. Existing sessions lose access on their next request.");
    return "redirect:/admin";
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public String invalid(IllegalArgumentException ex, RedirectAttributes flash) {
    flash.addFlashAttribute("error", ex.getMessage());
    return "redirect:/admin";
  }
}
