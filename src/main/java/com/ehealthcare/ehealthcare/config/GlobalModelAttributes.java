package com.ehealthcare.ehealthcare.config;

import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAttributes {

    @ModelAttribute
    public void addLoggedInUserInfo(Model model, Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            model.addAttribute("currentFullName", user.getHoTen());
            model.addAttribute("currentRole", user.getVaiTro());
            model.addAttribute("currentMaNV", user.getMaNhanVien());
        }
    }
}