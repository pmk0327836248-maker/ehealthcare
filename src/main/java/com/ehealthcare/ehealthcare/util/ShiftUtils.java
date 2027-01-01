package com.ehealthcare.ehealthcare.util;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.entity.CaTruc;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lớp tiện ích dùng chung xác định ca trực hiện hành theo khoảng nửa mở [GioBatDau, GioKetThuc).
 * (Thành viên 2 phụ trách — dùng chung cho Kiosk PKG02, Phòng khám PKG03 và Quản trị lịch trực PKG01).
 *
 * <p>Hỗ trợ đầy đủ ca qua nửa đêm (Ca Khuya, ví dụ 21:00–07:00):
 * <ul>
 *   <li>Từ 21:00 đến 23:59:59: khớp ca bắt đầu hôm nay ({@code ngayTruc = today}).</li>
 *   <li>Từ 00:00 đến 06:59:59: khớp ca bắt đầu hôm qua kết thúc hôm nay ({@code ngayTruc = today.minusDays(1)}).
 *       Giữ nguyên {@code NgayTruc} và {@code MaLichTruc} nên STT không bị reset lúc 00:00.</li>
 * </ul>
 */
@Component
public class ShiftUtils {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public record ActiveShift(
            CaTruc caTruc,
            LocalDate ngayTruc,
            LocalDateTime batDauThucTe,
            LocalDateTime ketThucThucTe
    ) {
        public String getKhungGioDisplay() {
            return caTruc.getGioBatDau().format(TIME_FMT) + " – " + caTruc.getGioKetThuc().format(TIME_FMT);
        }

        public String getHeaderDisplay() {
            return caTruc.getTenCaTruc() + " (" + getKhungGioDisplay() + ")";
        }

        public boolean isOvernight() {
            return ShiftUtils.isOvernightShift(caTruc.getGioBatDau(), caTruc.getGioKetThuc());
        }
    }

    public static boolean isOvernightShift(LocalTime gioBatDau, LocalTime gioKetThuc) {
        return gioBatDau != null && gioKetThuc != null && gioBatDau.isAfter(gioKetThuc);
    }

    public static LocalDateTime getShiftStartDateTime(LocalDate ngayTruc, CaTruc caTruc) {
        return LocalDateTime.of(ngayTruc, caTruc.getGioBatDau());
    }

    public static LocalDateTime getShiftEndDateTime(LocalDate ngayTruc, CaTruc caTruc) {
        LocalTime start = caTruc.getGioBatDau();
        LocalTime end = caTruc.getGioKetThuc();
        if (isOvernightShift(start, end) || start.equals(end)) {
            return LocalDateTime.of(ngayTruc.plusDays(1), end);
        }
        return LocalDateTime.of(ngayTruc, end);
    }

    public static boolean isTimeInShiftInstance(LocalDateTime now, LocalDate ngayTruc, CaTruc caTruc) {
        if (now == null || ngayTruc == null || caTruc == null
                || caTruc.getGioBatDau() == null || caTruc.getGioKetThuc() == null) {
            return false;
        }
        LocalDateTime start = getShiftStartDateTime(ngayTruc, caTruc);
        LocalDateTime end = getShiftEndDateTime(ngayTruc, caTruc);
        return !now.isBefore(start) && now.isBefore(end);
    }

    public Optional<ActiveShift> resolveCurrentShift(List<CaTruc> allShifts) {
        return resolveShiftAt(allShifts, LocalDateTime.now());
    }

    public Optional<ActiveShift> resolveShiftAt(List<CaTruc> allShifts, LocalDateTime dateTime) {
        if (allShifts == null || allShifts.isEmpty() || dateTime == null) {
            return Optional.empty();
        }

        LocalDate today = dateTime.toLocalDate();
        LocalDate yesterday = today.minusDays(1);

        List<CaTruc> activeShifts = allShifts.stream()
                .filter(this::isActiveShiftConfig)
                .sorted(Comparator.comparing(CaTruc::getThuTu, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CaTruc::getGioBatDau))
                .toList();

        // 1. Ca bắt đầu từ hôm nay (gồm cả Ca Khuya trước 00:00)
        for (CaTruc ca : activeShifts) {
            if (isTimeInShiftInstance(dateTime, today, ca)) {
                return Optional.of(new ActiveShift(
                        ca, today,
                        getShiftStartDateTime(today, ca),
                        getShiftEndDateTime(today, ca)));
            }
        }

        // 2. Ca qua đêm bắt đầu hôm qua và kết thúc hôm nay (Ca Khuya sau 00:00 giữ nguyên NgayTruc hôm qua)
        for (CaTruc ca : activeShifts) {
            if (isOvernightShift(ca.getGioBatDau(), ca.getGioKetThuc())
                    && isTimeInShiftInstance(dateTime, yesterday, ca)) {
                return Optional.of(new ActiveShift(
                        ca, yesterday,
                        getShiftStartDateTime(yesterday, ca),
                        getShiftEndDateTime(yesterday, ca)));
            }
        }

        return Optional.empty();
    }

    public boolean hasShiftStarted(LocalDate ngayTruc, CaTruc caTruc, LocalDateTime now) {
        return !now.isBefore(getShiftStartDateTime(ngayTruc, caTruc));
    }

    public boolean hasShiftEnded(LocalDate ngayTruc, CaTruc caTruc, LocalDateTime now) {
        return !now.isBefore(getShiftEndDateTime(ngayTruc, caTruc));
    }

    public boolean isTimeRangeOverlapping(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        if (startA == null || endA == null || startB == null || endB == null) {
            return false;
        }
        int sA = toMinutes(startA);
        int eA = toMinutes(endA);
        int sB = toMinutes(startB);
        int eB = toMinutes(endB);

        int[][] segsA = (sA < eA) ? new int[][]{{sA, eA}} : new int[][]{{sA, 1440}, {0, eA}};
        int[][] segsB = (sB < eB) ? new int[][]{{sB, eB}} : new int[][]{{sB, 1440}, {0, eB}};

        for (int[] a : segsA) {
            for (int[] b : segsB) {
                if (a[0] < b[1] && b[0] < a[1]) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isActiveShiftConfig(CaTruc ca) {
        if (ca == null || ca.getGioBatDau() == null || ca.getGioKetThuc() == null) {
            return false;
        }
        String trangThai = ca.getTrangThai();
        return trangThai == null || AppConstants.CA_DANG_AP_DUNG.equalsIgnoreCase(trangThai);
    }

    private int toMinutes(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }
}
