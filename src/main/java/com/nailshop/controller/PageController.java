package com.nailshop.controller;

import com.nailshop.service.AuthService.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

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
}