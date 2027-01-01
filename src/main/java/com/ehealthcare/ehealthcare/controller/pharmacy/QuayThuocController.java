package com.ehealthcare.ehealthcare.controller.pharmacy;

import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaTraCuuDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamLookupItemDto;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.service.pharmacy.QuayThuocService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * Controller Phân hệ Quầy phát thuốc &amp; Thu ngân (PKG04 - M06a / M06b).
 * Giai đoạn 1: Dựng khung 2 cột M06a/b và hoàn thiện UC13 (Tra cứu phiếu khám bệnh).
 */
@Controller
@RequestMapping({"/pharmacy", "/quay-thuoc-thu-ngan"})
@PreAuthorize("hasRole('PHARMACY')")
public class QuayThuocController {

    private final QuayThuocService quayThuocService;
    private final TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;

    public QuayThuocController(
            QuayThuocService quayThuocService,
            TaiKhoanNhanVienRepository taiKhoanNhanVienRepository) {
        this.quayThuocService = quayThuocService;
        this.taiKhoanNhanVienRepository = taiKhoanNhanVienRepository;
    }

    /**
     * Hiển thị khung 2 cột M06a/b và xử lý tra cứu phiếu khám UC13
     * theo Mã phiếu khám / Mã thẻ BH / Họ tên / SĐT.
     */
    @GetMapping
    public String hienThiManHinhQuayThuoc(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "maPhieuKham", required = false) String maPhieuKham,
            Authentication authentication,
            Model model) {

        KetQuaTraCuuDto ketQua = quayThuocService.traCuuPhieuKham(tuKhoa, maPhieuKham);
        List<PhieuKhamLookupItemDto> dsChoXuLy = quayThuocService.layDanhSachChoXuLyGanNhat();

        model.addAttribute("ketQua", ketQua);
        model.addAttribute("phieu", ketQua.getPhieuKhamDangChon());
        model.addAttribute("dsChoXuLy", dsChoXuLy);
        model.addAttribute("tenNhanVien", resolveTenNhanVien(authentication));

        return "pharmacy/m06-quay-thuoc";
    }

    /**
     * API JSON phục vụ tra cứu nhanh UC13 (NFR09 &lt; 1 giây) hoặc tích hợp kiểm thử.
     */
    @GetMapping("/api/tra-cuu")
    @ResponseBody
    public ResponseEntity<KetQuaTraCuuDto> traCuuApi(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "maPhieuKham", required = false) String maPhieuKham) {
        KetQuaTraCuuDto ketQua = quayThuocService.traCuuPhieuKham(tuKhoa, maPhieuKham);
        return ResponseEntity.ok(ketQua);
    }

    private String resolveTenNhanVien(Authentication authentication) {
        if (authentication == null) {
            return "Nhân viên quầy thuốc";
        }
        if (authentication.getPrincipal() instanceof CustomUserDetails user && user.getHoTen() != null) {
            return user.getHoTen();
        }
        if (authentication.getName() == null) {
            return "Nhân viên quầy thuốc";
        }
        return taiKhoanNhanVienRepository.findByTenDangNhap(authentication.getName())
                .map(TaiKhoanNhanVien::getHoTen)
                .orElse(authentication.getName());
    }
}
