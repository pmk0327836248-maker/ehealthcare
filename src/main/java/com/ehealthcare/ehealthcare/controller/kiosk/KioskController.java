package com.ehealthcare.ehealthcare.controller.kiosk;

import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskDoctorQueueDto;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskPatientSessionDto;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskSpecialtyDto;
import com.ehealthcare.ehealthcare.dto.kiosk.QueueTicketBm3Dto;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.service.kiosk.KioskService;
import com.ehealthcare.ehealthcare.util.ShiftUtils;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Controller Phân hệ Kiosk tự phục vụ (PKG02: M01–M04 — UC06, UC07, UC08, BM3).
 * (Thành viên 1 phụ trách — mở tự do /kiosk/** không yêu cầu đăng nhập theo FR42).
 */
@Controller
@RequestMapping("/kiosk")
@RequiredArgsConstructor
@Slf4j
public class KioskController {

    public static final String SESSION_KIOSK_PATIENT = "KIOSK_PATIENT_SESSION";
    private static final DateTimeFormatter HEADER_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm — dd/MM/yyyy");
    private static final DateTimeFormatter DATE_VN_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final KioskService kioskService;

    @GetMapping({"", "/"})
    public String viewScanScreenM01(HttpSession session, Model model) {
        session.removeAttribute(SESSION_KIOSK_PATIENT);
        populateKioskHeader(model, 1);
        return "kiosk/m01-scan";
    }

    @PostMapping("/quet-the")
    public String handleCardScan(
            @RequestParam("maTheTu") String maTheTu,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            KioskPatientSessionDto patientSession = kioskService.scanAndIdentifyCard(maTheTu);
            session.setAttribute(SESSION_KIOSK_PATIENT, patientSession);
            return "redirect:/kiosk/chuyen-khoa";
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("cardErrorCode", ex.getErrorCode());
            redirectAttributes.addFlashAttribute("cardErrorMessage", ex.getMessage());
            redirectAttributes.addFlashAttribute("lastScannedCode", maTheTu);
            return "redirect:/kiosk";
        } catch (DataAccessException ex) {
            log.error("Lỗi kết nối CSDL khi quét thẻ tại Kiosk", ex);
            redirectAttributes.addFlashAttribute("dbErrorMessage",
                    "Không thể kết nối cơ sở dữ liệu khi nhận diện thẻ. Vui lòng thử lại hoặc liên hệ nhân viên tiếp nhận.");
            return "redirect:/kiosk";
        }
    }

    @GetMapping("/chuyen-khoa")
    public String viewDepartmentsM02(HttpSession session, Model model) {
        KioskPatientSessionDto patient = getSessionPatient(session);
        if (patient == null) {
            return "redirect:/kiosk";
        }

        populateKioskHeader(model, 2);
        model.addAttribute("patient", patient);

        try {
            List<KioskSpecialtyDto> specialties = kioskService.getActiveSpecialtiesForKiosk();
            model.addAttribute("specialties", specialties);
            model.addAttribute("dbError", false);
        } catch (Exception ex) {
            log.error("Lỗi tải danh sách chuyên khoa tại M02 (UC07 Ex 1a)", ex);
            model.addAttribute("specialties", List.of());
            model.addAttribute("dbError", true);
            model.addAttribute("dbErrorMessage",
                    "Mất kết nối cơ sở dữ liệu khi tải danh sách chuyên khoa. Vui lòng bấm 'Thử lại' hoặc liên hệ quầy tiếp nhận.");
        }

        return "kiosk/m02-departments";
    }

    @GetMapping("/bac-si")
    public String viewDoctorsM03(
            @RequestParam("maChuyenKhoa") String maChuyenKhoa,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        KioskPatientSessionDto patient = getSessionPatient(session);
        if (patient == null) {
            return "redirect:/kiosk";
        }

        populateKioskHeader(model, 2);
        model.addAttribute("patient", patient);

        try {
            ChuyenKhoa specialty = kioskService.getActiveSpecialtyById(maChuyenKhoa);
            List<KioskDoctorQueueDto> doctors = kioskService.getOnDutyDoctorsForSpecialty(maChuyenKhoa);

            model.addAttribute("specialty", specialty);
            model.addAttribute("doctors", doctors);
            model.addAttribute("noDoctorsOnDuty", doctors.isEmpty());
            model.addAttribute("dbError", false);
            model.addAttribute("doctorIds", doctors.stream().map(KioskDoctorQueueDto::getMaBacSi).toList());
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("kioskErrorMessage", ex.getMessage());
            return "redirect:/kiosk/chuyen-khoa";
        } catch (Exception ex) {
            log.error("Lỗi tải danh sách bác sĩ trực tại M03", ex);
            model.addAttribute("doctors", List.of());
            model.addAttribute("doctorIds", List.of());
            model.addAttribute("noDoctorsOnDuty", false);
            model.addAttribute("dbError", true);
            model.addAttribute("dbErrorMessage",
                    "Mất kết nối cơ sở dữ liệu khi tải danh sách bác sĩ trực. Vui lòng thử lại.");
        }

        return "kiosk/m03-doctors";
    }

    @PostMapping("/dang-ky")
    public String registerQueueM03(
            @RequestParam("maChuyenKhoa") String maChuyenKhoa,
            @RequestParam("maLichTruc") Integer maLichTruc,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        KioskPatientSessionDto patient = getSessionPatient(session);
        if (patient == null) {
            return "redirect:/kiosk";
        }

        try {
            QueueTicketBm3Dto ticket = kioskService.registerQueueNumber(patient.getMaBenhNhan(), maLichTruc);
            session.removeAttribute(SESSION_KIOSK_PATIENT);
            return "redirect:/kiosk/phieu-stt/" + ticket.getMaLuotDK();
        } catch (BusinessException ex) {
            redirectAttributes.addFlashAttribute("kioskErrorMessage", ex.getMessage());
            redirectAttributes.addAttribute("maChuyenKhoa", maChuyenKhoa);
            return "redirect:/kiosk/bac-si";
        } catch (Exception ex) {
            log.error("Lỗi cấp số thứ tự tại Kiosk", ex);
            redirectAttributes.addFlashAttribute("kioskErrorMessage",
                    "Hệ thống tạm gián đoạn kết nối CSDL khi cấp số thứ tự. Vui lòng thử lại.");
            redirectAttributes.addAttribute("maChuyenKhoa", maChuyenKhoa);
            return "redirect:/kiosk/bac-si";
        }
    }

    @GetMapping("/phieu-stt/{maLuotDK}")
    public String viewTicketM04(@PathVariable("maLuotDK") Integer maLuotDK,
                                Model model,
                                RedirectAttributes ra) {
        populateKioskHeader(model, 3);
        try {
            QueueTicketBm3Dto ticket = kioskService.getQueueTicketBm3(maLuotDK);
            model.addAttribute("ticket", ticket);
            return "kiosk/m04-ticket-bm3";
        } catch (BusinessException ex) {
            ra.addFlashAttribute("cardErrorMessage", ex.getMessage());
            return "redirect:/kiosk";
        }
    }

    @PostMapping("/huy")
    public String cancelKioskSession(HttpSession session) {
        session.removeAttribute(SESSION_KIOSK_PATIENT);
        return "redirect:/kiosk";
    }

    @GetMapping("/api/doctors")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getDoctorsRealtimeSnapshot(
            @RequestParam("maChuyenKhoa") String maChuyenKhoa) {
        Map<String, Object> body = new HashMap<>();
        try {
            List<KioskDoctorQueueDto> doctors = kioskService.getOnDutyDoctorsForSpecialty(maChuyenKhoa);
            body.put("success", true);
            body.put("doctors", doctors);
            kioskService.getCurrentActiveShift().ifPresent(shift -> {
                body.put("shiftDisplay", shift.getHeaderDisplay());
                body.put("ngayTruc", shift.ngayTruc().format(DATE_VN_FMT));
            });
            return ResponseEntity.ok(body);
        } catch (Exception ex) {
            body.put("success", false);
            body.put("message", "Không thể tải trạng thái hàng đợi từ CSDL.");
            return ResponseEntity.internalServerError().body(body);
        }
    }

    private KioskPatientSessionDto getSessionPatient(HttpSession session) {
        Object attr = session.getAttribute(SESSION_KIOSK_PATIENT);
        return (attr instanceof KioskPatientSessionDto dto) ? dto : null;
    }

    private void populateKioskHeader(Model model, int currentStep) {
        LocalDateTime now = LocalDateTime.now();
        model.addAttribute("currentStep", currentStep);
        model.addAttribute("headerDateTime", now.format(HEADER_TIME_FMT));

        try {
            Optional<ShiftUtils.ActiveShift> shiftOpt = kioskService.getCurrentActiveShift();
            if (shiftOpt.isPresent()) {
                ShiftUtils.ActiveShift shift = shiftOpt.get();
                model.addAttribute("currentShiftHeader", shift.getHeaderDisplay());
                model.addAttribute("currentShiftDate", shift.ngayTruc().format(DATE_VN_FMT));
            } else {
                model.addAttribute("currentShiftHeader", "Chưa có ca trực hoạt động");
                model.addAttribute("currentShiftDate", now.toLocalDate().format(DATE_VN_FMT));
            }
        } catch (Exception ex) {
            model.addAttribute("currentShiftHeader", "Đang kết nối ca trực...");
            model.addAttribute("currentShiftDate", now.toLocalDate().format(DATE_VN_FMT));
        }
    }
}
