package com.uniswap.controller;

import com.uniswap.service.RegistrationOtpService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RegistrationOtpController {
  private final RegistrationOtpService otp;

  public RegistrationOtpController(RegistrationOtpService otp) {
    this.otp = otp;
  }

  @GetMapping("/register/verify")
  public String page(HttpSession session, Model model, RedirectAttributes flash) {
    try {
      model.addAttribute("email", otp.email(session.getId()));
      return "verify-registration";
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("error", ex.getMessage());
      return "redirect:/register";
    }
  }

  @PostMapping("/register/verify")
  public String verify(HttpSession session, @RequestParam String code, RedirectAttributes flash) {
    try {
      otp.verify(session.getId(), code);
      session.invalidate();
      flash.addFlashAttribute(
          "notice",
          "Your email is verified and your account has been created. Sign in to continue.");
      return "redirect:/login";
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("error", ex.getMessage());
      return "redirect:/register/verify";
    }
  }

  @PostMapping("/register/resend")
  public String resend(HttpSession session, RedirectAttributes flash) {
    try {
      otp.resend(session.getId());
      flash.addFlashAttribute("notice", "A new verification code was sent. Use the latest code.");
    } catch (IllegalArgumentException ex) {
      flash.addFlashAttribute("error", ex.getMessage());
    }
    return "redirect:/register/verify";
  }

  @PostMapping("/register/cancel")
  public String cancel(HttpSession session, RedirectAttributes flash) {
    otp.cancel(session.getId());
    flash.addFlashAttribute(
        "notice",
        "Registration cancelled. You can use another email now, or retry this email after its"
            + " verification window expires.");
    return "redirect:/register";
  }
}
