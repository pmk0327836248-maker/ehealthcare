package com.ehealthcare.ehealthcare.util;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.entity.CaTruc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ShiftUtilsTest {

    private ShiftUtils shiftUtils;
    private List<CaTruc> defaultFiveShifts;

    @BeforeEach
    void setUp() {
        shiftUtils = new ShiftUtils();
        defaultFiveShifts = List.of(
                createShift("CA1", "Ca Sáng", LocalTime.of(7, 0), LocalTime.of(11, 0), 1),
                createShift("CA2", "Ca Trưa", LocalTime.of(11, 0), LocalTime.of(13, 30), 2),
                createShift("CA3", "Ca Chiều", LocalTime.of(13, 30), LocalTime.of(17, 30), 3),
                createShift("CA4", "Ca Tối", LocalTime.of(17, 30), LocalTime.of(21, 0), 4),
                createShift("CA5", "Ca Khuya", LocalTime.of(21, 0), LocalTime.of(7, 0), 5)
        );
    }

    @Test
    @DisplayName("Khoảng nửa mở [07:00, 11:00): đúng 07:00 thuộc Ca Sáng, đúng 11:00 thuộc Ca Trưa")
    void halfOpenBoundariesWorkAccurately() {
        LocalDate d = LocalDate.of(2026, 11, 30);

        Optional<ShiftUtils.ActiveShift> at0700 = shiftUtils.resolveShiftAt(
                defaultFiveShifts, LocalDateTime.of(d, LocalTime.of(7, 0)));
        assertTrue(at0700.isPresent());
        assertEquals("Ca Sáng", at0700.get().caTruc().getTenCaTruc());
        assertEquals(d, at0700.get().ngayTruc());

        Optional<ShiftUtils.ActiveShift> at1100 = shiftUtils.resolveShiftAt(
                defaultFiveShifts, LocalDateTime.of(d, LocalTime.of(11, 0)));
        assertTrue(at1100.isPresent());
        assertEquals("Ca Trưa", at1100.get().caTruc().getTenCaTruc());
        assertEquals(d, at1100.get().ngayTruc());
    }

    @Test
    @DisplayName("Ca Khuya trước nửa đêm (21:00–23:59): NgayTruc là ngày hôm nay")
    void overnightShiftBeforeMidnightUsesTodayDate() {
        LocalDate nov30 = LocalDate.of(2026, 11, 30);
        Optional<ShiftUtils.ActiveShift> at2330 = shiftUtils.resolveShiftAt(
                defaultFiveShifts, LocalDateTime.of(nov30, LocalTime.of(23, 30)));

        assertTrue(at2330.isPresent());
        assertEquals("Ca Khuya", at2330.get().caTruc().getTenCaTruc());
        assertEquals(nov30, at2330.get().ngayTruc());
        assertTrue(at2330.get().isOvernight());
    }

    @Test
    @DisplayName("Ca Khuya sau 00:00 (00:00 và 06:59): GIỮ NGUYÊN NgayTruc hôm qua để không reset STT")
    void overnightShiftAfterMidnightRetainsYesterdayDate() {
        LocalDate dec01 = LocalDate.of(2026, 12, 1);
        LocalDate expectedYesterday = LocalDate.of(2026, 11, 30);

        Optional<ShiftUtils.ActiveShift> at0000 = shiftUtils.resolveShiftAt(
                defaultFiveShifts, LocalDateTime.of(dec01, LocalTime.of(0, 0)));
        assertTrue(at0000.isPresent());
        assertEquals("Ca Khuya", at0000.get().caTruc().getTenCaTruc());
        assertEquals(expectedYesterday, at0000.get().ngayTruc());

        Optional<ShiftUtils.ActiveShift> at0700NextDay = shiftUtils.resolveShiftAt(
                defaultFiveShifts, LocalDateTime.of(dec01, LocalTime.of(7, 0)));
        assertTrue(at0700NextDay.isPresent());
        assertEquals("Ca Sáng", at0700NextDay.get().caTruc().getTenCaTruc());
        assertEquals(dec01, at0700NextDay.get().ngayTruc());
    }

    @Test
    @DisplayName("Phát hiện chồng lấn khung giờ kể cả ca qua đêm")
    void detectsOverlappingTimeRangesIncludingOvernight() {
        assertFalse(shiftUtils.isTimeRangeOverlapping(
                LocalTime.of(21, 0), LocalTime.of(7, 0),
                LocalTime.of(7, 0), LocalTime.of(11, 0)));
        assertTrue(shiftUtils.isTimeRangeOverlapping(
                LocalTime.of(21, 0), LocalTime.of(7, 0),
                LocalTime.of(6, 30), LocalTime.of(11, 0)));
    }

    private CaTruc createShift(String code, String name, LocalTime start, LocalTime end, int order) {
        return CaTruc.builder()
                .maCaTruc(code)
                .tenCaTruc(name)
                .gioBatDau(start)
                .gioKetThuc(end)
                .thuTu(order)
                .trangThai(AppConstants.CA_DANG_AP_DUNG)
                .build();
    }
}
