package com.ehealthcare.ehealthcare.config;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class CustomUserDetails implements UserDetails {

    private final TaiKhoanNhanVien taiKhoan;

    public CustomUserDetails(TaiKhoanNhanVien taiKhoan) {
        this.taiKhoan = taiKhoan;
    }

    public String getMaNhanVien() { return taiKhoan.getMaNhanVien(); }
    public String getHoTen() { return taiKhoan.getHoTen(); }
    public String getVaiTro() { return taiKhoan.getVaiTro(); }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String springRole = switch (taiKhoan.getVaiTro()) {
            case AppConstants.ROLE_ADMIN -> "ROLE_ADMIN";
            case AppConstants.ROLE_DOCTOR -> "ROLE_DOCTOR";
            case AppConstants.ROLE_PHARMACY -> "ROLE_PHARMACY";
            default -> "ROLE_UNKNOWN";
        };
        return List.of(new SimpleGrantedAuthority(springRole));
    }

    @Override
    public String getPassword() { return taiKhoan.getMatKhauHash(); }

    @Override
    public String getUsername() { return taiKhoan.getTenDangNhap(); }

    @Override
    public boolean isAccountNonLocked() {
        return !AppConstants.TK_BI_KHOA.equals(taiKhoan.getTrangThai());
    }

    @Override
    public boolean isEnabled() {
        return AppConstants.TK_HOAT_DONG.equals(taiKhoan.getTrangThai());
    }
}