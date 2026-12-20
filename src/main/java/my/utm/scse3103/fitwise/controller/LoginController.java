package my.utm.scse3103.fitwise.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    @GetMapping("/")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String handleLogin(
            @RequestParam String email,
            @RequestParam String password,
            Model model) {

        if (email.isBlank() || password.isBlank()) {
            model.addAttribute("error", "Please enter both email and password.");
            return "login";
        }

        // For now, redirect straight to My Wardrobe
        return "redirect:/wardrobe";
    }
}