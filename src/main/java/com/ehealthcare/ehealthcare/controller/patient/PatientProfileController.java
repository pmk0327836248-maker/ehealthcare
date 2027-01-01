package com.ehealthcare.ehealthcare.controller.patient;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.dto.patient.HealthRecordFormDto;
import com.ehealthcare.ehealthcare.dto.patient.PatientCardFormDto;
import com.ehealthcare.ehealthcare.dto.patient.PatientSummaryDto;
import com.ehealthcare.ehealthcare.service.kiosk.KioskService;
import com.ehealthcare.ehealthcare.service.patient.PatientProfileService;
import com.ehealthcare.ehealthcare.util.ShiftUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

/**
 * Controller Quản lý Hồ sơ Bệnh nhân, Cấp thẻ BH (UC01 - M09a)
 * và Cập nhật Hồ sơ Sức khỏe định kỳ hằng năm (UC02 - M09b).
 * (Thành viên 1 phụ trách — định tuyến /admin/patients &amp; /admin/health-records thuộc ROLE_ADMIN).
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class PatientProfileController {

    private final PatientProfileService patientProfileService;
    private final KioskService kioskService;

    @GetMapping("/patients")
    public String viewPatientsM09a(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "editId", required = false) String editId,
            Model model) {

        populateAdminLayoutModel(model, "Hồ sơ Bệnh nhân & Thẻ Bảo hiểm (M09a)");

        List<PatientSummaryDto> patients = patientProfileService.searchPatients(keyword);
        model.addAttribute("patients", patients);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("insurancePackages", patientProfileService.getAllInsurancePackages());

        if (!model.containsAttribute("patientForm")) {
            if (editId != null && !editId.isBlank()) {
                try {
                    model.addAttribute("patientForm", patientProfileService.getPatientCardForm(editId));
                    model.addAttribute("isEditMode", true);
                } catch (BusinessException ex) {
                    model.addAttribute("errorMessage", ex.getMessage());
                    model.addAttribute("patientForm", createDefaultPatientForm());
                    model.addAttribute("isEditMode", false);
                }
            } else {
                model.addAttribute("patientForm", createDefaultPatientForm());
                model.addAttribute("isEditMode", false);
            }
        } else {
            PatientCardFormDto existing = (PatientCardFormDto) model.getAttribute("patientForm");
            model.addAttribute("isEditMode", existing != null && existing.getMaBenhNhan() != null && !existing.getMaBenhNhan().isBlank());
        }

        return "admin/patients";
    }

    @PostMapping("/patients/save")
    public String savePatientM09a(
            @ModelAttribute("patientForm") PatientCardFormDto form,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        boolean isCreate = form.getMaBenhNhan() == null || form.getMaBenhNhan().isBlank();
        String maNhanVien = extractMaNhanVien(authentication);

        try {
            PatientSummaryDto saved = patientProfileService.savePatientAndCard(form, maNhanVien);
            String msg = isCreate
                    ? "Đã cấp thẻ bảo hiểm '" + saved.getMaTheTu() + "' và lưu hồ sơ sức khỏe ban đầu thành công!"
                    : "Đã cập nhật hồ sơ bệnh nhân '" + saved.getHoTen() + "' (Thẻ: " + saved.getMaTheTu() + ") thành công!";
            redirectAttributes.addFlashAttribute("successMessage", msg);
            return "redirect:/admin/patients?editId=" + saved.getMaBenhNhan();
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            redirectAttributes.addFlashAttribute("patientForm", form);
            return "redirect:/admin/patients";
        }
    }

    @GetMapping("/health-records")
    public String viewHealthRecordsM09b(
            @RequestParam(value = "maBenhNhan", required = false) String maBenhNhan,
            @RequestParam(value = "keyword", required = false) String keyword,
            Model model) {

        populateAdminLayoutModel(model, "Hồ sơ Sức khỏe định kỳ hằng năm (M09b)");

        List<PatientSummaryDto> searchResults = patientProfileService.searchPatients(keyword);
        model.addAttribute("patients", searchResults);
        model.addAttribute("keyword", keyword != null ? keyword : "");

        PatientSummaryDto selectedPatient = null;
        try {
            if (maBenhNhan != null && !maBenhNhan.isBlank()) {
                selectedPatient = patientProfileService.getPatientSummaryById(maBenhNhan);
            } else if (keyword != null && !keyword.isBlank()) {
                selectedPatient = patientProfileService.findSinglePatientForBm2(keyword);
            } else if (!searchResults.isEmpty()) {
                selectedPatient = searchResults.get(0);
            }
        } catch (BusinessException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }

        model.addAttribute("selectedPatient", selectedPatient);
        if (selectedPatient != null) {
            model.addAttribute("healthHistory",
                    patientProfileService.getHealthRecordHistory(selectedPatient.getMaBenhNhan()));

            if (!model.containsAttribute("healthForm")) {
                HealthRecordFormDto form = new HealthRecordFormDto();
                form.setMaBenhNhan(selectedPatient.getMaBenhNhan());
                form.setNamCapNhat(LocalDate.now().getYear());
                form.setNgayDo(LocalDate.now());
                form.setGhiChu("Định kỳ năm " + LocalDate.now().getYear());
                form.setDiaChi(selectedPatient.getDiaChi());
                form.setSdtBenhNhan(selectedPatient.getSdtBenhNhan());
                form.setSdtNguoiNha(selectedPatient.getSdtNguoiNha());
                model.addAttribute("healthForm", form);
            }
        }

        return "admin/health-records";
    }

    @PostMapping("/health-records/save")
    public String saveHealthRecordM09b(
            @ModelAttribute("healthForm") HealthRecordFormDto form,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        String maNhanVien = extractMaNhanVien(authentication);
        try {
            patientProfileService.addAnnualHealthRecord(form, maNhanVien);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Đã lưu bản ghi sức khỏe định kỳ năm " + form.getNamCapNhat()
                            + " thành công (bảo toàn toàn bộ lịch sử các năm trước theo BR16)!");
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            redirectAttributes.addFlashAttribute("healthForm", form);
        }

        return (form.getMaBenhNhan() != null && !form.getMaBenhNhan().isBlank())
                ? "redirect:/admin/health-records?maBenhNhan=" + form.getMaBenhNhan()
                : "redirect:/admin/health-records";
    }

    private PatientCardFormDto createDefaultPatientForm() {
        PatientCardFormDto form = new PatientCardFormDto();
        form.setGioiTinh("Nam");
        form.setMaLoaiBH("BH1");
        form.setNgayCap(LocalDate.now());
        form.setNgayHetHan(LocalDate.now().plusYears(1));
        form.setTrangThaiThe(AppConstants.THE_DANG_HIEU_LUC);
        form.setNhomMau("O");
        form.setYeuToRh("Rh+");
        return form;
    }

    private void populateAdminLayoutModel(Model model, String pageTitle) {
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("moduleName", "Phân hệ Quản lý & Hệ thống (PKG01)");
        model.addAttribute("showSidebar", true);
        model.addAttribute("activeMenu", "patients");
        model.addAttribute("todayDate", LocalDate.now());
        String shiftLabel = kioskService.getCurrentActiveShift()
                .map(ShiftUtils.ActiveShift::getHeaderDisplay)
                .orElse("Hệ thống hoạt động 24/7");
        model.addAttribute("currentShiftLabel", shiftLabel);
    }

    private String extractMaNhanVien(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user.getMaNhanVien();
        }
        return null;
    }
}
