package com.ehealthcare.ehealthcare.controller.auth;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AuthController {

    @GetMapping("/")
    public String home(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return switch (user.getVaiTro()) {
                case AppConstants.ROLE_ADMIN -> "redirect:/admin/patients";
                case AppConstants.ROLE_DOCTOR -> "redirect:/clinic";
                case AppConstants.ROLE_PHARMACY -> "redirect:/pharmacy";
                default -> "redirect:/login";
            };
        }
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginPage(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails) {
            return "redirect:/";
        }
        return "auth/login";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "auth/access-denied";
    }
}
