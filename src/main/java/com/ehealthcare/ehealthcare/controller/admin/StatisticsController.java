package com.ehealthcare.ehealthcare.controller.admin;

import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsReportDto;
import com.ehealthcare.ehealthcare.repository.BacSiRepository;
import com.ehealthcare.ehealthcare.repository.ChuyenKhoaRepository;
import com.ehealthcare.ehealthcare.service.statistics.StatisticsExportService;
import com.ehealthcare.ehealthcare.service.statistics.StatisticsService;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Controller Phân hệ Thống kê Doanh thu &amp; Lượt khám (UC17 - M13).
 *
 * <p>Đăng ký route {@code /admin/statistics} để tự động kích hoạt liên kết
 * "Thống kê báo cáo" trên Sidebar của TV4 ({@link StaffNavigation#statisticsAvailable()}),
 * bảo vệ theo vai trò {@code ROLE_ADMIN} ({@code Nhân viên quản lý}).
 */
@Controller
@RequestMapping("/admin/statistics")
@PreAuthorize("hasRole('ADMIN')")
public class StatisticsController {

    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final StatisticsService statisticsService;
    private final StatisticsExportService exportService;
    private final ChuyenKhoaRepository chuyenKhoaRepository;
    private final BacSiRepository bacSiRepository;

    public StatisticsController(
            StatisticsService statisticsService,
            StatisticsExportService exportService,
            ChuyenKhoaRepository chuyenKhoaRepository,
            BacSiRepository bacSiRepository) {
        this.statisticsService = statisticsService;
        this.exportService = exportService;
        this.chuyenKhoaRepository = chuyenKhoaRepository;
        this.bacSiRepository = bacSiRepository;
    }

    /**
     * M13: Hiển thị trang Thống kê Doanh thu &amp; Lượt khám (5 KPI, biểu đồ cột chồng Chart.js, bảng đối khớp).
     */
    @GetMapping
    public String statisticsPage(
            @RequestParam(name = "cheDoThoiGian", defaultValue = "RANGE") String cheDoThoiGian,
            @RequestParam(name = "tuNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
            @RequestParam(name = "denNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
            @RequestParam(name = "ngayChon", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngayChon,
            @RequestParam(name = "thangChon", required = false) String thangChon,
            @RequestParam(name = "namChon", required = false) Integer namChon,
            @RequestParam(name = "maChuyenKhoa", required = false) String maChuyenKhoa,
            @RequestParam(name = "maBacSi", required = false) String maBacSi,
            Model model) {

        LocalDate today = LocalDate.now();
        model.addAttribute("pageTitle", "Thống kê doanh thu & lượt khám");
        model.addAttribute("activeMenu", "statistics");
        model.addAttribute("specialties", chuyenKhoaRepository.findAll(Sort.by("tenChuyenKhoa")));
        model.addAttribute("doctors", bacSiRepository.findAllWithChuyenKhoaOrderByHoTen());

        String normalizedMode = (cheDoThoiGian == null || cheDoThoiGian.isBlank()) ? "RANGE" : cheDoThoiGian.trim().toUpperCase();
        model.addAttribute("cheDoThoiGian", normalizedMode);
        model.addAttribute("ngayChon", ngayChon != null ? ngayChon : today);
        model.addAttribute("thangChon", (thangChon != null && !thangChon.isBlank()) ? thangChon : YearMonth.from(today).toString());
        model.addAttribute("namChon", namChon != null ? namChon : today.getYear());
        model.addAttribute("maChuyenKhoa", maChuyenKhoa != null ? maChuyenKhoa : "");
        model.addAttribute("maBacSi", maBacSi != null ? maBacSi : "");

        try {
            StatisticsReportDto report = statisticsService.buildReport(
                    normalizedMode, tuNgay, denNgay, ngayChon, thangChon, namChon, maChuyenKhoa, maBacSi);
            model.addAttribute("report", report);
            model.addAttribute("tuNgay", report.getTuNgay());
            model.addAttribute("denNgay", report.getDenNgay());
            model.addAttribute("filterError", null);
        } catch (BusinessException ex) {
            // Chặn tuNgay > denNgay: giữ nguyên giá trị người dùng nhập & hiện cảnh báo đỏ
            StatisticsReportDto emptyReport = new StatisticsReportDto();
            emptyReport.setCheDoThoiGian(normalizedMode);
            emptyReport.setTuNgay(tuNgay != null ? tuNgay : today.withDayOfMonth(1));
            emptyReport.setDenNgay(denNgay != null ? denNgay : today);
            emptyReport.setTenChuyenKhoaLoc("Tất cả chuyên khoa");
            emptyReport.setTenBacSiLoc("Tất cả bác sĩ");

            model.addAttribute("report", emptyReport);
            model.addAttribute("tuNgay", tuNgay);
            model.addAttribute("denNgay", denNgay);
            model.addAttribute("filterError", ex.getMessage());
        }

        return "admin/statistics";
    }

    /**
     * API JSON cho dữ liệu biểu đồ Chart.js &amp; kiểm thử tự động UC17.
     */
    @GetMapping("/api")
    @ResponseBody
    public ResponseEntity<?> statisticsApi(
            @RequestParam(name = "cheDoThoiGian", defaultValue = "RANGE") String cheDoThoiGian,
            @RequestParam(name = "tuNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
            @RequestParam(name = "denNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
            @RequestParam(name = "ngayChon", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngayChon,
            @RequestParam(name = "thangChon", required = false) String thangChon,
            @RequestParam(name = "namChon", required = false) Integer namChon,
            @RequestParam(name = "maChuyenKhoa", required = false) String maChuyenKhoa,
            @RequestParam(name = "maBacSi", required = false) String maBacSi) {
        try {
            StatisticsReportDto report = statisticsService.buildReport(
                    cheDoThoiGian, tuNgay, denNgay, ngayChon, thangChon, namChon, maChuyenKhoa, maBacSi);
            return ResponseEntity.ok(report);
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest().body(Map.of("errorCode", ex.getErrorCode(), "message", ex.getMessage()));
        }
    }

    /**
     * Xuất báo cáo Excel (.xlsx - Apache POI) khớp bộ lọc hiện hành.
     */
    @GetMapping("/export/excel")
    public ResponseEntity<?> exportExcel(
            @RequestParam(name = "cheDoThoiGian", defaultValue = "RANGE") String cheDoThoiGian,
            @RequestParam(name = "tuNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
            @RequestParam(name = "denNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
            @RequestParam(name = "ngayChon", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngayChon,
            @RequestParam(name = "thangChon", required = false) String thangChon,
            @RequestParam(name = "namChon", required = false) Integer namChon,
            @RequestParam(name = "maChuyenKhoa", required = false) String maChuyenKhoa,
            @RequestParam(name = "maBacSi", required = false) String maBacSi,
            Authentication authentication) {
        try {
            StatisticsReportDto report = statisticsService.buildReport(
                    cheDoThoiGian, tuNgay, denNgay, ngayChon, thangChon, namChon, maChuyenKhoa, maBacSi);
            byte[] bytes = exportService.exportExcel(report, resolveStaffName(authentication));

            String fileName = "BaoCao_ThongKe_eHealthCare_"
                    + report.getTuNgay().format(FILE_DATE_FMT) + "_"
                    + report.getDenNgay().format(FILE_DATE_FMT) + ".xlsx";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDisposition(ContentDisposition.attachment()
                    .filename(fileName, StandardCharsets.UTF_8).build());
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(ex.getMessage());
        }
    }

    /**
     * Xuất báo cáo PDF (.pdf - OpenPDF font Unicode tiếng Việt) khớp bộ lọc hiện hành.
     */
    @GetMapping("/export/pdf")
    public ResponseEntity<?> exportPdf(
            @RequestParam(name = "cheDoThoiGian", defaultValue = "RANGE") String cheDoThoiGian,
            @RequestParam(name = "tuNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tuNgay,
            @RequestParam(name = "denNgay", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate denNgay,
            @RequestParam(name = "ngayChon", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ngayChon,
            @RequestParam(name = "thangChon", required = false) String thangChon,
            @RequestParam(name = "namChon", required = false) Integer namChon,
            @RequestParam(name = "maChuyenKhoa", required = false) String maChuyenKhoa,
            @RequestParam(name = "maBacSi", required = false) String maBacSi,
            Authentication authentication) {
        try {
            StatisticsReportDto report = statisticsService.buildReport(
                    cheDoThoiGian, tuNgay, denNgay, ngayChon, thangChon, namChon, maChuyenKhoa, maBacSi);
            byte[] bytes = exportService.exportPdf(report, resolveStaffName(authentication));

            String fileName = "BaoCao_ThongKe_eHealthCare_"
                    + report.getTuNgay().format(FILE_DATE_FMT) + "_"
                    + report.getDenNgay().format(FILE_DATE_FMT) + ".pdf";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(ContentDisposition.attachment()
                    .filename(fileName, StandardCharsets.UTF_8).build());
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (BusinessException ex) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(ex.getMessage());
        }
    }

    private String resolveStaffName(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user.getHoTen();
        }
        return (authentication != null && authentication.getName() != null)
                ? authentication.getName()
                : "Nhân viên quản lý";
    }
}
