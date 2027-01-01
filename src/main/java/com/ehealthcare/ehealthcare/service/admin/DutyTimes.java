package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.CaTruc;
import com.ehealthcare.ehealthcare.entity.LichTruc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Mốc bắt đầu thuộc ca, mốc kết thúc thuộc ca kế. Ngày trực luôn là ngày bắt đầu. */
public record DutyTimes(LocalDateTime start, LocalDateTime end) {
    public static DutyTimes on(LocalDate day, LocalTime start, LocalTime end) {
        LocalDate last = end.isAfter(start) ? day : day.plusDays(1);
        return new DutyTimes(day.atTime(start), last.atTime(end));
    }

    public static DutyTimes of(LichTruc duty) {
        CaTruc shift = duty.getCaTruc();
        return on(duty.getNgayTruc(), shift.getGioBatDau(), shift.getGioKetThuc());
    }

    public boolean contains(LocalDateTime time) {
        return !time.isBefore(start) && time.isBefore(end);
    }

    public static boolean active(CaTruc shift, LocalDateTime time) {
        LocalDate day = time.toLocalDate();
        return on(day, shift.getGioBatDau(), shift.getGioKetThuc()).contains(time)
            || on(day.minusDays(1), shift.getGioBatDau(), shift.getGioKetThuc()).contains(time);
    }

    public boolean overlaps(DutyTimes other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
