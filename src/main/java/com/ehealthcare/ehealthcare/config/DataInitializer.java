package com.ehealthcare.ehealthcare.config;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final TaiKhoanNhanVienRepository taiKhoanRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (taiKhoanRepository.count() == 0) {
            String mkMacDinh = passwordEncoder.encode("123456");
            taiKhoanRepository.saveAll(List.of(
                    TaiKhoanNhanVien.builder()
                            .maNhanVien("NV001").tenDangNhap("admin").matKhauHash(mkMacDinh)
                            .hoTen("Phạm Minh Khoa").vaiTro(AppConstants.ROLE_ADMIN)
                            .trangThai(AppConstants.TK_HOAT_DONG).build(),
                    TaiKhoanNhanVien.builder()
                            .maNhanVien("NV002").tenDangNhap("bacsi1").matKhauHash(mkMacDinh)
                            .hoTen("BS. Chí Kò").vaiTro(AppConstants.ROLE_DOCTOR)
                            .trangThai(AppConstants.TK_HOAT_DONG).build(),
                    TaiKhoanNhanVien.builder()
                            .maNhanVien("NV003").tenDangNhap("quaythuoc1").matKhauHash(mkMacDinh)
                            .hoTen("Lê Thị Thu Ngân").vaiTro(AppConstants.ROLE_PHARMACY)
                            .trangThai(AppConstants.TK_HOAT_DONG).build(),
                    TaiKhoanNhanVien.builder()
                            .maNhanVien("NV004").tenDangNhap("khoatest").matKhauHash(mkMacDinh)
                            .hoTen("Phạm Tài Khoản Khóa").vaiTro(AppConstants.ROLE_DOCTOR)
                            .trangThai(AppConstants.TK_BI_KHOA).build()
            ));
        }
    }
}