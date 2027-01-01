package com.ehealthcare.ehealthcare.controller.clinic;

import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.dto.clinic.ClinicWorkspaceDto;
import com.ehealthcare.ehealthcare.dto.clinic.MedicalHistoryResponseDto;
import com.ehealthcare.ehealthcare.dto.clinic.MedicineSearchDto;
import com.ehealthcare.ehealthcare.dto.clinic.NextPatientCallResponse;
import com.ehealthcare.ehealthcare.dto.clinic.PhieuKhamBm4Dto;
import com.ehealthcare.ehealthcare.dto.clinic.SavePhieuKhamRequest;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.service.clinic.ClinicExamService;
import com.ehealthcare.ehealthcare.service.clinic.ClinicQueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller Phân hệ Phòng khám Bác sĩ (PKG03: M05a, M05b, bản in BM4 — UC09–UC12).
 * (Thành viên 2 phụ trách — toàn bộ /clinic/** bảo vệ bởi ROLE_DOCTOR trong SecurityConfig).
 */
@Controller
@RequestMapping("/clinic")
@RequiredArgsConstructor
@Slf4j
public class ClinicController {

    private final ClinicQueueService clinicQueueService;
    private final ClinicExamService clinicExamService;

    @GetMapping({"", "/"})
    public String viewClinicM05a(Authentication authentication, Model model) {
        model.addAttribute("pageTitle", "Phòng khám Bác sĩ (M05a)");
        model.addAttribute("moduleName", "Phân hệ Khám bệnh & Kê đơn (PKG03)");
        model.addAttribute("showSidebar", false);

        try {
            BacSi doctor = resolveDoctor(authentication);
            ClinicWorkspaceDto workspace = clinicQueueService.loadWorkspace(doctor);
            model.addAttribute("workspace", workspace);
            model.addAttribute("specialties", clinicQueueService.getAllSpecialtiesForFilter());
            model.addAttribute("dbError", false);
        } catch (BusinessException ex) {
            model.addAttribute("dbError", false);
            model.addAttribute("clinicErrorMessage", ex.getMessage());
            model.addAttribute("specialties", List.of());
        } catch (Exception ex) {
            log.error("Lỗi kết nối CSDL khi mở Phòng khám M05a", ex);
            model.addAttribute("dbError", true);
            model.addAttribute("dbErrorMessage",
                    "Mất kết nối cơ sở dữ liệu khi tải danh sách bệnh nhân chờ. Vui lòng bấm 'Tải lại danh sách chờ'.");
            model.addAttribute("specialties", List.of());
        }
        return "clinic/index";
    }

    @GetMapping("/phieu-kham/{maPhieuKham}/in-bm4")
    public String printPhieuKhamBm4(@PathVariable("maPhieuKham") String maPhieuKham, Model model) {
        PhieuKhamBm4Dto bm4 = clinicExamService.getPhieuKhamBm4(maPhieuKham);
        model.addAttribute("bm4", bm4);
        return "clinic/print-bm4";
    }

    @GetMapping("/api/workspace")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getWorkspaceApi(Authentication authentication) {
        try {
            BacSi doctor = resolveDoctor(authentication);
            ClinicWorkspaceDto workspace = clinicQueueService.loadWorkspace(doctor);
            return ResponseEntity.ok(Map.of("success", true, "workspace", workspace));
        } catch (BusinessException ex) {
            return errorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi API tải workspace phòng khám", ex);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "DB_ERROR",
                    "Mất kết nối CSDL khi nạp danh sách chờ. Vui lòng thử lại.");
        }
    }

    @PostMapping("/api/goi-tiep-theo")
    @ResponseBody
    public ResponseEntity<?> callNextPatientApi(
            @RequestParam(value = "confirmSkip", defaultValue = "false") boolean confirmSkip,
            Authentication authentication) {
        try {
            BacSi doctor = resolveDoctor(authentication);
            NextPatientCallResponse result = clinicQueueService.callNextPatient(doctor, confirmSkip);
            return ResponseEntity.ok(result);
        } catch (BusinessException ex) {
            return errorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi gọi STT tiếp theo UC12", ex);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "DB_ERROR",
                    "Lỗi hệ thống khi gọi số thứ tự tiếp theo.");
        }
    }

    @PostMapping("/api/vang-mat")
    @ResponseBody
    public ResponseEntity<?> markAbsentApi(Authentication authentication) {
        try {
            BacSi doctor = resolveDoctor(authentication);
            NextPatientCallResponse result = clinicQueueService.markCurrentPatientAbsent(doctor);
            return ResponseEntity.ok(result);
        } catch (BusinessException ex) {
            return errorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi đánh dấu vắng mặt FR25", ex);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "DB_ERROR",
                    "Lỗi hệ thống khi đánh dấu vắng mặt.");
        }
    }

    @PostMapping("/api/phieu-kham")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> savePhieuKhamApi(
            @RequestBody SavePhieuKhamRequest request,
            Authentication authentication) {
        try {
            BacSi doctor = resolveDoctor(authentication);
            String maNv = extractMaNhanVien(authentication);
            PhieuKhamBm4Dto saved = clinicExamService.savePhieuKhamAndDonThuoc(request, doctor, maNv);
            ClinicWorkspaceDto updatedWs = clinicQueueService.loadWorkspace(doctor);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", true);
            body.put("message", saved.isCoDonThuoc()
                    ? "Đã lưu Phiếu khám " + saved.getMaPhieuKham() + " cùng đơn thuốc thành công!"
                    : "Đã lưu Phiếu khám " + saved.getMaPhieuKham() + " (Không có đơn thuốc) thành công!");
            body.put("phieuKham", saved);
            body.put("workspace", updatedWs);
            return ResponseEntity.ok(body);
        } catch (BusinessException ex) {
            return errorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi lưu phiếu khám UC10/UC11", ex);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "DB_ERROR",
                    "Lỗi kết nối CSDL khi lưu phiếu khám bệnh.");
        }
    }

    @GetMapping("/api/thuoc/search")
    @ResponseBody
    public ResponseEntity<List<MedicineSearchDto>> searchMedicinesApi(
            @RequestParam(value = "q", defaultValue = "") String query) {
        return ResponseEntity.ok(clinicExamService.searchActiveMedicines(query));
    }

    @GetMapping("/api/benh-nhan/{maBenhNhan}/lich-su")
    @ResponseBody
    public ResponseEntity<?> getMedicalHistoryM05bApi(
            @PathVariable("maBenhNhan") String maBenhNhan,
            @RequestParam(value = "tuNgay", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
            @RequestParam(value = "denNgay", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
            @RequestParam(value = "maChuyenKhoa", required = false) String maChuyenKhoa) {
        try {
            MedicalHistoryResponseDto history = clinicQueueService.getReadOnlyMedicalHistory(
                    maBenhNhan, tuNgay, denNgay, maChuyenKhoa);
            return ResponseEntity.ok(Map.of("success", true, "history", history));
        } catch (BusinessException ex) {
            return errorResponse(HttpStatus.BAD_REQUEST, ex.getErrorCode(), ex.getMessage());
        } catch (Exception ex) {
            log.error("Lỗi tra cứu lịch sử khám M05b", ex);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "DB_ERROR",
                    "Không thể tải lịch sử khám bệnh từ cơ sở dữ liệu.");
        }
    }

    private BacSi resolveDoctor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return clinicQueueService.resolveLoggedInDoctor(user.getMaNhanVien(), user.getUsername());
        }
        String uname = authentication != null ? authentication.getName() : null;
        return clinicQueueService.resolveLoggedInDoctor(null, uname);
    }

    private String extractMaNhanVien(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user.getMaNhanVien();
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> errorResponse(HttpStatus status, String code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", false);
        body.put("errorCode", code);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
