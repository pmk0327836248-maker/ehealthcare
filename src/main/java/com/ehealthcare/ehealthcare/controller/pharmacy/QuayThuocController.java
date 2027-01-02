package com.ehealthcare.ehealthcare.controller.pharmacy;

import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.dto.pharmacy.BaoDonBatThuongRequest;
import com.ehealthcare.ehealthcare.dto.pharmacy.HoaDonBm5Dto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaThaoTacQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaTraCuuDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhatThuocRequest;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamLookupItemDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.ThanhToanRequest;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.service.pharmacy.QuayThuocService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * Controller Phân hệ Quầy phát thuốc &amp; Thu ngân (PKG04 - M06a / M06b / M07 - UC13, UC14, UC15).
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
     * M06a / M06b: Hiển thị khung 2 cột và xử lý tra cứu phiếu khám UC13.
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
     * UC13 API: Tra cứu nhanh phiếu khám dạng JSON.
     */
    @GetMapping("/api/tra-cuu")
    @ResponseBody
    public ResponseEntity<KetQuaTraCuuDto> traCuuApi(
            @RequestParam(name = "tuKhoa", required = false) String tuKhoa,
            @RequestParam(name = "maPhieuKham", required = false) String maPhieuKham) {
        KetQuaTraCuuDto ketQua = quayThuocService.traCuuPhieuKham(tuKhoa, maPhieuKham);
        return ResponseEntity.ok(ketQua);
    }

    /**
     * UC14 (M06a -> M07): Xác nhận thu tiền, lưu HoaDon ('Đã thanh toán'),
     * chuyển PhieuKham sang 'Chờ phát thuốc' (nếu có đơn), ghi Audit Log BR20 và trả dữ liệu BM5.
     */
    @PostMapping("/api/thanh-toan")
    @ResponseBody
    public ResponseEntity<KetQuaThaoTacQuayThuocDto> xacNhanThanhToanApi(
            @Valid @RequestBody ThanhToanRequest request,
            BindingResult bindingResult,
            Authentication authentication) {
        if (bindingResult.hasErrors()) {
            return ResponseEntity.badRequest().body(
                    KetQuaThaoTacQuayThuocDto.error("VALIDATION_ERROR", firstErrorMessage(bindingResult)));
        }
        String maNhanVien = resolveMaNhanVien(authentication);
        KetQuaThaoTacQuayThuocDto result = quayThuocService.xacNhanThanhToan(request.getMaPhieuKham(), maNhanVien);
        return ResponseEntity.ok(result);
    }

    /**
     * UC14 (M07 - In lại BM5): Lấy dữ liệu Hóa đơn BM5 đã thanh toán cho phiếu khám.
     */
    @GetMapping("/api/hoa-don/{maPhieuKham}")
    @ResponseBody
    public ResponseEntity<KetQuaThaoTacQuayThuocDto> layHoaDonBm5Api(@PathVariable("maPhieuKham") String maPhieuKham) {
        HoaDonBm5Dto bm5 = quayThuocService.layHoaDonBm5(maPhieuKham);
        return ResponseEntity.ok(KetQuaThaoTacQuayThuocDto.ok("Đã tải dữ liệu hóa đơn BM5.", null, bm5));
    }

    /**
     * UC15 (M06b): Xác nhận đã phát thuốc, kiểm tra đủ tồn kho, trừ kho đúng 1 lần (BR18),
     * cập nhật 'Đã phát thuốc' &amp; ghi Audit Log BR20.
     */
    @PostMapping("/api/phat-thuoc")
    @ResponseBody
    public ResponseEntity<KetQuaThaoTacQuayThuocDto> xacNhanPhatThuocApi(
            @Valid @RequestBody PhatThuocRequest request,
            BindingResult bindingResult,
            Authentication authentication) {
        if (bindingResult.hasErrors()) {
            return ResponseEntity.badRequest().body(
                    KetQuaThaoTacQuayThuocDto.error("VALIDATION_ERROR", firstErrorMessage(bindingResult)));
        }
        String maNhanVien = resolveMaNhanVien(authentication);
        KetQuaThaoTacQuayThuocDto result = quayThuocService.xacNhanPhatThuoc(request.getMaPhieuKham(), maNhanVien);
        return ResponseEntity.ok(result);
    }

    /**
     * UC15 (BR19): Báo đơn thuốc bất thường, chuyển trạng thái 'Tạm dừng xác nhận'
     * kèm lý do và ghi Audit Log BR20.
     */
    @PostMapping("/api/bao-bat-thuong")
    @ResponseBody
    public ResponseEntity<KetQuaThaoTacQuayThuocDto> baoDonBatThuongApi(
            @Valid @RequestBody BaoDonBatThuongRequest request,
            BindingResult bindingResult,
            Authentication authentication) {
        if (bindingResult.hasErrors()) {
            return ResponseEntity.badRequest().body(
                    KetQuaThaoTacQuayThuocDto.error("VALIDATION_ERROR", firstErrorMessage(bindingResult)));
        }
        String maNhanVien = resolveMaNhanVien(authentication);
        KetQuaThaoTacQuayThuocDto result = quayThuocService.baoDonBatThuong(
                request.getMaPhieuKham(), request.getLyDoBatThuong(), maNhanVien);
        return ResponseEntity.ok(result);
    }

    @ExceptionHandler(BusinessException.class)
    @ResponseBody
    public ResponseEntity<KetQuaThaoTacQuayThuocDto> handleBusinessException(BusinessException ex) {
        HttpStatus status = switch (ex.getErrorCode()) {
            case "EXAM_NOT_FOUND" -> HttpStatus.NOT_FOUND;
            case "INVALID_PARAM", "BR19_REASON_REQUIRED" -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status)
                .body(KetQuaThaoTacQuayThuocDto.error(ex.getErrorCode(), ex.getMessage()));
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

    private String resolveMaNhanVien(Authentication authentication) {
        if (authentication == null) {
            throw new BusinessException("UNAUTHENTICATED", "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        }
        if (authentication.getPrincipal() instanceof CustomUserDetails user && user.getMaNhanVien() != null) {
            return user.getMaNhanVien();
        }
        if (authentication.getName() != null) {
            return taiKhoanNhanVienRepository.findByTenDangNhap(authentication.getName())
                    .map(TaiKhoanNhanVien::getMaNhanVien)
                    .orElseThrow(() -> new BusinessException("UNAUTHENTICATED",
                            "Không tìm thấy hồ sơ nhân viên cho tài khoản: " + authentication.getName()));
        }
        throw new BusinessException("UNAUTHENTICATED", "Không xác định được mã nhân viên đang đăng nhập.");
    }

    private String firstErrorMessage(BindingResult bindingResult) {
        if (bindingResult.getFieldError() != null && bindingResult.getFieldError().getDefaultMessage() != null) {
            return bindingResult.getFieldError().getDefaultMessage();
        }
        return "Dữ liệu yêu cầu không hợp lệ.";
    }
}
