package com.ehealthcare.ehealthcare.service.auth;

import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final TaiKhoanNhanVienRepository taiKhoanRepository;

    @Override
    public UserDetails loadUserByUsername(String tenDangNhap) throws UsernameNotFoundException {
        TaiKhoanNhanVien tk = taiKhoanRepository.findByTenDangNhap(tenDangNhap)
                .orElseThrow(() -> new UsernameNotFoundException("Không tìm thấy tài khoản: " + tenDangNhap));
        return new CustomUserDetails(tk);
    }
}