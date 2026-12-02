package com.uniswap.service;

import com.uniswap.model.*;
import com.uniswap.repository.*;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.*;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminService {
  private static final Logger LOG = LoggerFactory.getLogger(AdminService.class);
  private final UserRepository users;
  private final ItemRepository items;
  private final CategoryRepository categories;
  private final PurchaseRequestRepository requests;
  private final TradeRepository trades;
  private final MarketplaceReportRepository reports;
  private final PlatformSettingsRepository settings;
  private final EmailNotifications notifications;

  public AdminService(
      ItemRepository items,
      CategoryRepository categories,
      PurchaseRequestRepository requests,
      UserRepository users,
      TradeRepository trades,
      MarketplaceReportRepository reports,
      PlatformSettingsRepository settings,
      EmailNotifications notifications) {
    this.users = users;
    this.items = items;
    this.categories = categories;
    this.requests = requests;
    this.trades = trades;
    this.reports = reports;
    this.settings = settings;
    this.notifications = notifications;
  }

  public List<User> users() {
    return users.findAll(Sort.by(Sort.Direction.DESC, "id"));
  }

  @Transactional
  public void setAccountEnabled(Long id, boolean enabled) {
    User user = user(id);
    boolean superAdmin =
        SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
            .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPER_ADMIN"));
    if (user.getRole() == Role.SUPER_ADMIN || (user.getRole() == Role.ADMIN && !superAdmin))
      throw new IllegalArgumentException("This administrator account is protected.");
    user.setEnabled(enabled);
    audit(enabled ? "restore-account" : "suspend-account", id);
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void changeRole(Long id, Role role) {
    User user = user(id);
    if (user.getRole() == Role.SUPER_ADMIN || role == Role.SUPER_ADMIN)
      throw new IllegalArgumentException("The Super Admin role is managed during bootstrap.");
    user.changeRole(role);
    audit("set-role-" + role.name(), id);
  }

  public List<Item> listings() {
    return items.findAll(Sort.by(Sort.Direction.DESC, "listedAt"));
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void removeListing(Long id) {
    Item item = lockListing(id);
    if (item.getStatus() != ItemStatus.AVAILABLE)
      throw new IllegalArgumentException("Only available listings can be removed.");
    item.withdraw();
    requests
        .findByItemIdAndStatus(id, RequestStatus.PENDING)
        .forEach(r -> r.setStatus(RequestStatus.REJECTED));
    audit("remove-listing", id);
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void reviewListing(Long id, boolean approve) {
    Item item = lockListing(id);
    if (item.getStatus() != ItemStatus.PENDING)
      throw new IllegalArgumentException("This listing is no longer awaiting approval.");
    if (approve) {
      item.approve();
      notifications.listingPublished(item);
    } else {
      item.withdraw();
    }
    audit(approve ? "approve-listing" : "reject-listing", id);
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void editListing(
      Long id,
      Long categoryId,
      String title,
      String description,
      BigDecimal price,
      ItemCondition condition) {
    Item item = lockListing(id);
    if (item.getStatus() != ItemStatus.AVAILABLE && item.getStatus() != ItemStatus.PENDING)
      throw new IllegalArgumentException("Only available and pending listings can be edited.");
    MarketplaceService.validateListing(title, description, price);
    if (!requests.findByItemIdAndStatus(id, RequestStatus.PENDING).isEmpty())
      throw new IllegalArgumentException("Resolve pending requests before editing this listing.");
    Category category =
        categories
            .findById(categoryId)
            .orElseThrow(() -> new IllegalArgumentException("Choose a valid category."));
    item.update(category, title, description, price, condition);
    audit("edit-listing", id);
  }

  @Transactional
  public void addCategory(String name) {
    Category category = categories.save(new Category(categoryName(name, null)));
    audit("add-category", category.getId());
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public void renameCategory(Long id, String name) {
    category(id).rename(categoryName(name, id));
    audit("rename-category", id);
  }

  @Transactional
  public void deleteCategory(Long id) {
    Category category = category(id);
    if (items.existsByCategoryId(id))
      throw new IllegalArgumentException(
          "This category is used by listings and cannot be deleted.");
    categories.delete(category);
    audit("delete-category", id);
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  public Operations operations() {
    return new Operations(
        requests.findAll(Sort.by(Sort.Direction.DESC, "requestedAt")),
        trades.findAll(Sort.by(Sort.Direction.DESC, "completedAt")),
        reports.findAllByOrderByFiledAtDesc());
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public void updatePlatform(
      String headline, String description, String announcement, boolean requireApproval) {
    PlatformSettings platform = settings.findById(1).orElseGet(PlatformSettings::new);
    platform.update(
        text(headline, 110), text(description, 300), text(announcement, 240), requireApproval);
    settings.save(platform);
    audit("update-platform", 1L);
  }

  @PreAuthorize("hasRole('SUPER_ADMIN')")
  @Transactional
  public void resolveReport(Long id, String resolution) {
    if (resolution.isBlank()) throw new IllegalArgumentException("Enter a resolution.");
    MarketplaceReport report =
        reports
            .findForUpdate(id)
            .orElseThrow(() -> new IllegalArgumentException("Report not found."));
    report.resolve(text(resolution, 500));
    audit("resolve-report", id);
  }

  private User user(Long id) {
    return users
        .findForUpdate(id)
        .orElseThrow(() -> new IllegalArgumentException("Account not found."));
  }

  private Item lockListing(Long id) {
    return items
        .findByIdForUpdate(id)
        .orElseThrow(() -> new IllegalArgumentException("Listing not found."));
  }

  private Category category(Long id) {
    return categories
        .findById(id)
        .orElseThrow(() -> new IllegalArgumentException("Category not found."));
  }

  private String categoryName(String name, Long id) {
    String candidate = text(name, 60);
    if (candidate.isBlank()) throw new IllegalArgumentException("Enter a category name.");
    if (categories.findAll().stream()
        .anyMatch(c -> !c.getId().equals(id) && c.getName().equalsIgnoreCase(candidate)))
      throw new IllegalArgumentException("That category already exists.");
    return candidate;
  }

  private String text(String input, int maxLength) {
    String value = input.trim();
    if (value.length() > maxLength)
      throw new IllegalArgumentException("Enter at most " + maxLength + " characters.");
    return value;
  }

  private void audit(String action, Long targetId) {
    Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    String actor = principal instanceof User user ? user.getId().toString() : "system";
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            LOG.info("admin action={} actorId={} targetId={}", action, actor, targetId);
          }
        });
  }

  public record Operations(
      List<PurchaseRequest> requests, List<Trade> trades, List<MarketplaceReport> reports) {}
}
