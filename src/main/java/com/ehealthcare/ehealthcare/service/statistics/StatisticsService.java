package com.ehealthcare.ehealthcare.service.statistics;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsGroupRowDto;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsInvoiceRowDto;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsReportDto;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.repository.BacSiRepository;
import com.ehealthcare.ehealthcare.repository.ChuyenKhoaRepository;
import com.ehealthcare.ehealthcare.repository.HoaDonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Dịch vụ nghiệp vụ Thống kê Doanh thu &amp; Lượt khám (UC17 - M13).
 *
 * <ul>
 *     <li>Chặn tuyệt đối điều kiện sai {@code tuNgay > denNgay}.</li>
 *     <li>Chỉ cộng trực tiếp các bản ghi {@code HoaDon} có {@code TrangThai = 'Đã thanh toán'} (BR18).</li>
 *     <li>Tính tổng 5 KPI và các bảng phân nhóm hoàn toàn bằng {@code BigDecimal} đối khớp từng đồng (NFR05).</li>
 * </ul>
 */
@Service
public class StatisticsService {

    private static final DateTimeFormatter DATE_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HoaDonRepository hoaDonRepository;
    private final ChuyenKhoaRepository chuyenKhoaRepository;
    private final BacSiRepository bacSiRepository;

    public StatisticsService(
            HoaDonRepository hoaDonRepository,
            ChuyenKhoaRepository chuyenKhoaRepository,
            BacSiRepository bacSiRepository) {
        this.hoaDonRepository = hoaDonRepository;
        this.chuyenKhoaRepository = chuyenKhoaRepository;
        this.bacSiRepository = bacSiRepository;
    }

    /**
     * Chuẩn hóa khoảng ngày theo chế độ lọc (RANGE / DAY / MONTH / YEAR) và tổng hợp báo cáo UC17.
     */
    @Transactional(readOnly = true)
    public StatisticsReportDto buildReport(
            String cheDoThoiGianRaw,
            LocalDate tuNgayInput,
            LocalDate denNgayInput,
            LocalDate ngayChon,
            String thangChon,
            Integer namChon,
            String maChuyenKhoaRaw,
            String maBacSiRaw) {

        String cheDo = normalizeMode(cheDoThoiGianRaw);
        LocalDate today = LocalDate.now();
        LocalDate tuNgay;
        LocalDate denNgay;

        switch (cheDo) {
            case "DAY" -> {
                LocalDate d = (ngayChon != null) ? ngayChon : (tuNgayInput != null ? tuNgayInput : today);
                tuNgay = d;
                denNgay = d;
            }
            case "MONTH" -> {
                YearMonth ym = parseYearMonth(thangChon, today);
                tuNgay = ym.atDay(1);
                denNgay = ym.atEndOfMonth();
            }
            case "YEAR" -> {
                int year = (namChon != null && namChon >= 2000 && namChon <= 2100) ? namChon : today.getYear();
                tuNgay = LocalDate.of(year, 1, 1);
                denNgay = LocalDate.of(year, 12, 31);
            }
            default -> {
                tuNgay = (tuNgayInput != null) ? tuNgayInput : today.withDayOfMonth(1);
                denNgay = (denNgayInput != null) ? denNgayInput : today;
            }
        }

        // Quy tắc bắt buộc UC17 (M13): Chặn tuNgay > denNgay
        if (tuNgay.isAfter(denNgay)) {
            throw new BusinessException("INVALID_DATE_RANGE",
                    "Khoảng thời gian không hợp lệ: Từ ngày (" + tuNgay.format(DATE_VN)
                            + ") không được lớn hơn Đến ngày (" + denNgay.format(DATE_VN) + ").");
        }

        String maChuyenKhoa = normalizeFilter(maChuyenKhoaRaw);
        String maBacSi = normalizeFilter(maBacSiRaw);

        LocalDateTime startInclusive = tuNgay.atStartOfDay();
        LocalDateTime endExclusive = denNgay.plusDays(1).atStartOfDay();

        // BR18: Chỉ lấy trực tiếp các hóa đơn 'Đã thanh toán'
        List<HoaDon> paidInvoices = hoaDonRepository.findPaidInvoicesForStatistics(
                AppConstants.HD_DA_THANH_TOAN,
                startInclusive,
                endExclusive,
                maChuyenKhoa,
                maBacSi
        );

        return aggregate(cheDo, tuNgay, denNgay, maChuyenKhoa, maBacSi, paidInvoices);
    }

    private StatisticsReportDto aggregate(
            String cheDo,
            LocalDate tuNgay,
            LocalDate denNgay,
            String maChuyenKhoa,
            String maBacSi,
            List<HoaDon> paidInvoices) {

        StatisticsReportDto report = new StatisticsReportDto();
        report.setCheDoThoiGian(cheDo);
        report.setTuNgay(tuNgay);
        report.setDenNgay(denNgay);
        report.setMaChuyenKhoa(maChuyenKhoa);
        report.setMaBacSi(maBacSi);
        report.setThoiDiemXuat(LocalDateTime.now());
        report.setTenChuyenKhoaLoc(resolveSpecialtyFilterLabel(maChuyenKhoa));
        report.setTenBacSiLoc(resolveDoctorFilterLabel(maBacSi));

        long tongLuotKham = 0;
        BigDecimal tongTienKham = BigDecimal.ZERO;
        BigDecimal tongTienThuoc = BigDecimal.ZERO;
        BigDecimal tongChiPhi = BigDecimal.ZERO;
        BigDecimal tongTienBHChiTra = BigDecimal.ZERO;
        BigDecimal tongThucThu = BigDecimal.ZERO;

        Map<String, StatisticsGroupRowDto> bySpecialty = new LinkedHashMap<>();
        Map<String, StatisticsGroupRowDto> byDoctor = new LinkedHashMap<>();
        Map<LocalDate, StatisticsGroupRowDto> byDate = new TreeMap<>();
        List<StatisticsInvoiceRowDto> invoiceRows = new ArrayList<>();

        for (HoaDon hd : paidInvoices) {
            // Phòng thủ lần 2 cho BR18 ngay cả khi dữ liệu test đưa vào thủ công
            if (!AppConstants.HD_DA_THANH_TOAN.equals(hd.getTrangThai())) {
                continue;
            }

            BigDecimal kham = safe(hd.getTienKham());
            BigDecimal thuoc = safe(hd.getTienThuoc());
            BigDecimal tong = (hd.getTongChiPhi() != null) ? hd.getTongChiPhi() : kham.add(thuoc);
            BigDecimal bh = safe(hd.getTienBHChiTra());
            BigDecimal thuc = (hd.getTienBNThucThu() != null) ? hd.getTienBNThucThu() : tong.subtract(bh);

            tongLuotKham += 1;
            tongTienKham = tongTienKham.add(kham);
            tongTienThuoc = tongTienThuoc.add(thuoc);
            tongChiPhi = tongChiPhi.add(tong);
            tongTienBHChiTra = tongTienBHChiTra.add(bh);
            tongThucThu = tongThucThu.add(thuc);

            PhieuKham pk = hd.getPhieuKham();
            ChuyenKhoa ck = (pk != null) ? pk.getChuyenKhoa() : null;
            BacSi bs = (pk != null) ? pk.getBacSi() : null;

            String ckCode = (ck != null && ck.getMaChuyenKhoa() != null) ? ck.getMaChuyenKhoa() : "KHAC";
            String ckName = (ck != null && ck.getTenChuyenKhoa() != null) ? ck.getTenChuyenKhoa() : "Khác";
            bySpecialty.computeIfAbsent(ckCode, k -> new StatisticsGroupRowDto(ckCode, ckName, null))
                    .addInvoice(kham, thuoc, tong, bh, thuc);

            String bsCode = (bs != null && bs.getMaBacSi() != null) ? bs.getMaBacSi() : "KHAC";
            String bsName = formatDoctorName(bs);
            byDoctor.computeIfAbsent(bsCode, k -> new StatisticsGroupRowDto(bsCode, bsName, ckName))
                    .addInvoice(kham, thuoc, tong, bh, thuc);

            LocalDate payDate = (hd.getNgayThanhToan() != null) ? hd.getNgayThanhToan().toLocalDate() : tuNgay;
            String dateLabel = payDate.format(DATE_VN);
            byDate.computeIfAbsent(payDate, k -> new StatisticsGroupRowDto(payDate.toString(), dateLabel, null))
                    .addInvoice(kham, thuoc, tong, bh, thuc);

            StatisticsInvoiceRowDto row = new StatisticsInvoiceRowDto();
            row.setMaHoaDon(hd.getMaHoaDon());
            row.setMaPhieuKham(pk != null ? pk.getMaPhieuKham() : "");
            row.setNgayThanhToan(hd.getNgayThanhToan());
            row.setHoTenBenhNhan(pk != null && pk.getBenhNhan() != null ? pk.getBenhNhan().getHoTen() : "");
            row.setTenChuyenKhoa(ckName);
            row.setTenBacSi(bsName);
            row.setTenLoaiBH(hd.getLoaiBaoHiem() != null ? hd.getLoaiBaoHiem().getTenLoaiBH() : "Không bảo hiểm");
            row.setTienKham(kham);
            row.setTienThuoc(thuoc);
            row.setTongChiPhi(tong);
            row.setTienBHChiTra(bh);
            row.setThucThu(thuc);
            row.setTenThuNgan(hd.getNhanVienThuNgan() != null ? hd.getNhanVienThuNgan().getHoTen() : "");
            invoiceRows.add(row);
        }

        // Sắp xếp chuyên khoa & bác sĩ theo Thực thu giảm dần (hòa thì theo tên tăng dần)
        List<StatisticsGroupRowDto> specialtyRows = bySpecialty.values().stream()
                .sorted(Comparator.comparing(StatisticsGroupRowDto::getThucThu).reversed()
                        .thenComparing(StatisticsGroupRowDto::getTenNhom))
                .toList();

        List<StatisticsGroupRowDto> doctorRows = byDoctor.values().stream()
                .sorted(Comparator.comparing(StatisticsGroupRowDto::getThucThu).reversed()
                        .thenComparing(StatisticsGroupRowDto::getTenNhom))
                .toList();

        List<StatisticsGroupRowDto> dateRows = new ArrayList<>(byDate.values());

        report.setTongLuotKham(tongLuotKham);
        report.setTongTienKham(tongTienKham);
        report.setTongTienThuoc(tongTienThuoc);
        report.setTongChiPhi(tongChiPhi);
        report.setTongTienBHChiTra(tongTienBHChiTra);
        report.setTongThucThu(tongThucThu);
        report.setTheoChuyenKhoa(specialtyRows);
        report.setTheoBacSi(doctorRows);
        report.setTheoNgay(dateRows);
        report.setDanhSachHoaDon(invoiceRows);
        return report;
    }

    private String resolveSpecialtyFilterLabel(String maChuyenKhoa) {
        if (maChuyenKhoa == null) {
            return "Tất cả chuyên khoa";
        }
        return chuyenKhoaRepository.findById(maChuyenKhoa)
                .map(ChuyenKhoa::getTenChuyenKhoa)
                .orElse(maChuyenKhoa);
    }

    private String resolveDoctorFilterLabel(String maBacSi) {
        if (maBacSi == null) {
            return "Tất cả bác sĩ";
        }
        return bacSiRepository.findById(maBacSi)
                .map(this::formatDoctorName)
                .orElse(maBacSi);
    }

    private String formatDoctorName(BacSi bs) {
        if (bs == null) {
            return "Không rõ";
        }
        String td = bs.getTrinhDo();
        return (td != null && !td.isBlank()) ? (td + " " + bs.getHoTen()) : bs.getHoTen();
    }

    private String normalizeMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "RANGE";
        }
        return switch (raw.trim().toUpperCase()) {
            case "DAY", "MONTH", "YEAR", "RANGE" -> raw.trim().toUpperCase();
            default -> "RANGE";
        };
    }

    private YearMonth parseYearMonth(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return YearMonth.from(fallback);
        }
        try {
            return YearMonth.parse(raw.trim());
        } catch (Exception ex) {
            return YearMonth.from(fallback);
        }
    }

    private String normalizeFilter(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    private BigDecimal safe(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
