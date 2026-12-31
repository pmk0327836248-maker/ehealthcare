// 4. TaiKhoanNhanVienRepository.java (dùng cho UC16 - Spring Security)
package com.ehealthcare.ehealthcare.repository;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface TaiKhoanNhanVienRepository extends JpaRepository<TaiKhoanNhanVien, String> {
    Optional<TaiKhoanNhanVien> findByTenDangNhap(String tenDangNhap);
}