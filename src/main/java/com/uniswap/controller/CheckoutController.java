package com.uniswap.controller;

import com.uniswap.model.*;
import com.uniswap.repository.ItemRepository;
import com.uniswap.service.MarketplaceService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CheckoutController {
  private static final int MAX_CART_ITEMS = 20;
  private final ItemRepository items;
  private final MarketplaceService market;

  public CheckoutController(ItemRepository items, MarketplaceService market) {
    this.items = items;
    this.market = market;
  }

  @GetMapping("/cart")
  public String cart() {
    return "cart";
  }

  @GetMapping("/checkout")
  public String checkout(
      @RequestParam(name = "item", required = false) List<Long> ids,
      @AuthenticationPrincipal User buyer,
      Model model) {
    if (ids == null || ids.isEmpty()) return "redirect:/cart";
    if (ids.size() > MAX_CART_ITEMS) {
      model.addAttribute("error", "You can request up to 20 listings at a time.");
      model.addAttribute("eligible", List.of());
      return "checkout";
    }
    ids = ids.stream().filter(Objects::nonNull).toList();
    var eligible = eligible(ids, buyer);
    model.addAttribute("eligible", eligible);
    int unavailable = (int) ids.stream().distinct().count() - eligible.size();
    model.addAttribute("unavailable", unavailable);
    return "checkout";
  }

  @PostMapping("/checkout")
  public String submit(
      @RequestParam(name = "item", required = false) List<Long> ids,
      @AuthenticationPrincipal User buyer,
      RedirectAttributes flash) {
    if (ids == null || ids.isEmpty() || ids.size() > MAX_CART_ITEMS) {
      flash.addFlashAttribute("error", "Choose between 1 and 20 listings.");
      return "redirect:/cart";
    }
    List<Long> sent = new ArrayList<>();
    var uniqueIds = ids.stream().filter(Objects::nonNull).distinct().toList();
    if (uniqueIds.isEmpty()) return "redirect:/cart";
    for (Long id : uniqueIds) {
      try {
        market.requestItem(id, buyer, "");
        sent.add(id);
      } catch (IllegalArgumentException ex) {
        // Each request uses the existing service transaction and may fail independently.
      }
    }
    flash.addFlashAttribute(
        "cartSentIds", sent.stream().map(String::valueOf).collect(Collectors.joining(",")));
    if (!sent.isEmpty())
      flash.addFlashAttribute(
          "notice",
          sent.size() == 1 ? "Purchase request sent." : sent.size() + " purchase requests sent.");
    int failed = uniqueIds.size() - sent.size();
    if (failed > 0)
      flash.addFlashAttribute(
          "error",
          failed
              + (failed == 1
                  ? " listing could not be requested."
                  : " listings could not be requested.")
              + " Check availability or whether you already sent a request.");
    return sent.isEmpty() ? "redirect:/cart" : "redirect:/requests";
  }

  private List<Item> eligible(List<Long> ids, User buyer) {
    var byId = new HashMap<Long, Item>();
    items.findAllById(ids).stream()
        .filter(
            i ->
                i.getStatus() == ItemStatus.AVAILABLE
                    && i.getSeller().isEnabled()
                    && !i.getSeller().getId().equals(buyer.getId()))
        .forEach(i -> byId.put(i.getId(), i));
    return ids.stream().distinct().map(byId::get).filter(Objects::nonNull).toList();
  }
}
