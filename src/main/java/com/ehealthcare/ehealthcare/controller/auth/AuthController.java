package com.ehealthcare.ehealthcare.controller.auth;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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

    // --- 3 route khung tạm để kiểm chứng phân quyền UC16 (TV2, TV3, TV4 sẽ thay bằng Controller nghiệp vụ thật) ---
    @GetMapping("/admin/patients")
    public String adminPatientsPlaceholder(Model model) {
        model.addAttribute("pageTitle", "Hồ sơ Bệnh nhân & Thẻ Bảo hiểm (M09a)");
        model.addAttribute("moduleName", "Phân hệ Quản lý & Hệ thống (PKG01)");
        model.addAttribute("showSidebar", true);
        model.addAttribute("activeMenu", "patients");
        return "admin/patients";
    }

    @GetMapping("/clinic")
    public String clinicPlaceholder(Model model) {
        model.addAttribute("pageTitle", "Phòng khám Bác sĩ (M05a)");
        model.addAttribute("moduleName", "Phân hệ Khám bệnh & Kê đơn (PKG03)");
        model.addAttribute("showSidebar", false);
        return "clinic/index";
    }

    @GetMapping("/pharmacy")
    public String pharmacyPlaceholder(Model model) {
        model.addAttribute("pageTitle", "Quầy phát thuốc & Thu ngân (M06a)");
        model.addAttribute("moduleName", "Phân hệ Quầy thuốc & Thu ngân (PKG04)");
        model.addAttribute("showSidebar", false);
        return "pharmacy/index";
    }
}