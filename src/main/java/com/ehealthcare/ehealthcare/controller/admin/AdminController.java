package com.ehealthcare.ehealthcare.controller.admin;

import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.repository.*;
import com.ehealthcare.ehealthcare.service.admin.*;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDate;
import java.util.*;
import com.ehealthcare.ehealthcare.entity.*;
import org.springframework.http.converter.HttpMessageNotReadableException;

import static com.ehealthcare.ehealthcare.common.AppConstants.*;

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final DoctorService doctors;
    private final CatalogService catalog;
    private final SettingsService settings;
    private final StaffShifts shifts;
    private final ScheduleStore schedule;
    private final ChuyenKhoaRepository specialties;
    private final ThuocRepository medicines;
    private final LoaiBaoHiemRepository insurance;

    @GetMapping("/doctors")
    String doctors(@RequestParam(required=false) LocalDate day, Model model) {
        if (day == null) day = LocalDate.now();
        model.addAttribute("day", day);
        var allDoctors = schedule.doctors();
        var active = shifts.applicable();
        var rows = new LinkedHashMap<String, CaTruc>();
        var rooms = new TreeSet<String>();
        var grid = new HashMap<String, Map<String, LichTruc>>();
        active.forEach(c -> rows.put(c.getMaCaTruc(), c));
        allDoctors.forEach(b -> rooms.add(b.getPhongMacDinh()));
        for (var duty : schedule.on(day)) {
            var c = duty.getCaTruc();
            rooms.add(duty.getMaPhongKham());
            rows.putIfAbsent(c.getMaCaTruc(), c); // Cả phiên bản cũ trên lịch sử.
            grid.computeIfAbsent(c.getMaCaTruc(), k -> new HashMap<>()).put(duty.getMaPhongKham(), duty);
        }
        model.addAttribute("rooms", rooms);
        model.addAttribute("grid", grid);
        model.addAttribute("rows", rows.values());
        model.addAttribute("shifts", active);
        model.addAttribute("doctors", allDoctors);
        var filters = specialties.findAll(Sort.by("tenChuyenKhoa"));
        model.addAttribute("filters", filters);
        model.addAttribute("specialties", filters.stream()
                .filter(k -> DM_DANG_SU_DUNG.equals(k.getTrangThai())).toList());
        return page(model, "doctors", "Bác sĩ và lịch trực");
    }

    @GetMapping("/catalog")
    String specialties(Model model) { return catalog(model, false); }

    @GetMapping("/catalog/medicines")
    String medicines(Model model) { return catalog(model, true); }

    private String catalog(Model model, boolean stock) {
        model.addAttribute("stock", stock);
        if (stock) model.addAttribute("medicines", medicines.findAll(Sort.by("maThuoc")));
        else model.addAttribute("specialties", specialties.findAll(Sort.by("maChuyenKhoa")));
        return page(model, "catalog", stock ? "Kho thuốc" : "Chuyên khoa");
    }

    @GetMapping("/config")
    String config(Model model) {
        var active = shifts.applicable();
        var plans = insurance.findAll(Sort.by("maLoaiBH"));
        model.addAttribute("shifts", active);
        model.addAttribute("plans", plans);
        model.addAttribute("revision", settings.revision(active, plans));
        model.addAttribute("shiftDefaults", List.of(
                List.of("Ca Sáng","07:00","11:00"), List.of("Ca Trưa","11:00","14:00"),
                List.of("Ca Chiều","14:00","17:30"), List.of("Ca Tối","17:30","21:00"),
                List.of("Ca Khuya","21:00","07:00")));
        model.addAttribute("planDefaults", Map.of("BH1",List.of(100000,50,500000), "BH2",List.of(300000,80,1000000)));
        return page(model, "config", "Cấu hình quy định");
    }

    private String page(Model model, String menu, String title) {
        model.addAttribute("pageTitle", title);
        model.addAttribute("activeMenu", menu);
        return "admin/" + menu;
    }

    @PostMapping("/doctors/save") @ResponseBody
    void saveDoctor(AdminForms.Doctor form, @RequestParam boolean create) {
        doctors.save(form, create);
    }

    @PostMapping("/doctors/status") @ResponseBody
    void doctorStatus(@RequestParam String id, @RequestParam boolean active) {
        doctors.setWorking(id, active);
    }

    @PostMapping("/doctors/duties") @ResponseBody
    void assign(AdminForms.Duty form) {
        doctors.assign(form);
    }

    @PostMapping("/catalog/specialties/save") @ResponseBody
    void saveSpecialty(AdminForms.Specialty form, @RequestParam boolean create,
                       @AuthenticationPrincipal CustomUserDetails user) {
        catalog.saveSpecialty(form, create, user.getMaNhanVien());
    }

    @PostMapping("/catalog/specialties/status") @ResponseBody
    void specialtyStatus(@RequestParam String id, @RequestParam boolean active,
                         @AuthenticationPrincipal CustomUserDetails user) {
        catalog.setSpecialtyActive(id, active, user.getMaNhanVien());
    }

    @PostMapping("/catalog/medicines/save") @ResponseBody
    void saveMedicine(AdminForms.Medicine form, @RequestParam boolean create,
                      @AuthenticationPrincipal CustomUserDetails user) {
        catalog.saveMedicine(form, create, user.getMaNhanVien());
    }

    @PostMapping("/catalog/medicines/status") @ResponseBody
    void medicineStatus(@RequestParam String id, @RequestParam boolean active,
                        @AuthenticationPrincipal CustomUserDetails user) {
        catalog.setMedicineActive(id, active, user.getMaNhanVien());
    }

    @PostMapping("/catalog/medicines/receive") @ResponseBody
    void receive(@RequestParam String id, @RequestParam int quantity, @AuthenticationPrincipal CustomUserDetails user) {
        catalog.receive(id, quantity, user.getMaNhanVien());
    }

    @PostMapping("/config") @ResponseBody
    void saveConfig(@RequestBody AdminForms.Configuration form, @AuthenticationPrincipal CustomUserDetails user) {
        settings.save(form, user.getMaNhanVien());
    }

    @PostMapping("/config/shifts") @ResponseBody
    void shift(AdminForms.Shift form, @AuthenticationPrincipal CustomUserDetails user) {
        settings.shift(form, user.getMaNhanVien());
    }

    @PostMapping("/config/insurance") @ResponseBody
    void plan(AdminForms.Insurance form, @AuthenticationPrincipal CustomUserDetails user) {
        settings.insurance(form, user.getMaNhanVien());
    }

    @ExceptionHandler(AdminRule.class) @ResponseBody @ResponseStatus(HttpStatus.CONFLICT)
    String rejected(AdminRule ex) { return ex.getMessage(); }

    @ExceptionHandler(DataIntegrityViolationException.class) @ResponseBody @ResponseStatus(HttpStatus.CONFLICT)
    String conflict() { return "Dữ liệu bị trùng hoặc vi phạm ràng buộc. Kiểm tra mã, tên và lịch trực."; }

    @ExceptionHandler({BindException.class, ConstraintViolationException.class, MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class})
    @ResponseBody @ResponseStatus(HttpStatus.BAD_REQUEST)
    String invalid() { return "Kiểm tra trường bắt buộc, định dạng mã, ngày giờ và giới hạn số."; }
}
