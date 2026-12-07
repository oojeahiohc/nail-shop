package com.nailshop.controller;

import com.nailshop.service.AuthService.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class PageController {

    @GetMapping("/")
    public String index() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login(@AuthenticationPrincipal AccountPrincipal user) {
        return user == null ? "login" : "redirect:/dashboard";
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal AccountPrincipal user,
            Model model) {
        model.addAttribute("userName", user.getDisplayName());
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "dashboard";
    }
    
    @GetMapping("/settings")
    public String settings(Model model) {
        model.addAttribute("admin", true);
        return "settings/index";
    }
    
    // 고객 관리 화면
    @GetMapping("/customers")
    public String customers(@AuthenticationPrincipal AccountPrincipal user,
            Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "customer/list";
    }

    // 고객 상세 화면 (API 조회에 필요한 고객 ID 전달)
    @GetMapping("/customers/{customer_id}")
    public String customer(@PathVariable("customer_id") Long id,
            @AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        model.addAttribute("customerId", id);
        return "customer/detail";
    }
    
    // 회원권 관리 화면
    @GetMapping("/memberships")
    public String memberships(@AuthenticationPrincipal AccountPrincipal user,
            Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "membership/list";
    }
    
    // 예약 관리 화면
    @GetMapping("/reservations")
    public String reservations(@AuthenticationPrincipal AccountPrincipal user,
            Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "reservation/list";
    }

    // 예약 등록 화면
    @GetMapping("/reservations/create")
    public String createReservation(@AuthenticationPrincipal AccountPrincipal user,
            Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "reservation/create";
    }

    // 예약 상세 화면
    @GetMapping("/reservations/{reservation_id}")
    public String reservation(@PathVariable("reservation_id") Long id,
            @AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        model.addAttribute("reservationId", id);
        return "reservation/detail";
    }
    
    // 결제 관리 화면
    @GetMapping("/payments")
    public String payments(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "payment/list";
    }
    
    @GetMapping("/sales")
    public String sales(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("admin", "ADMIN".equals(user.getRole()));
        return "sales/index";
    }
}