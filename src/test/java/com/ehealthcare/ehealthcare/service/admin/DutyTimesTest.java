package com.ehealthcare.ehealthcare.service.admin;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class DutyTimesTest {
    private final LocalDate date = LocalDate.of(2026, 12, 31);
    private final DutyTimes night = DutyTimes.on(date, LocalTime.of(21,0), LocalTime.of(7,0));

    @Test
    void midnightDoesNotChangeDutyDate() {
        assertTrue(night.contains(date.atTime(21,0)));
        assertTrue(night.contains(date.plusDays(1).atStartOfDay()));
        assertFalse(night.contains(date.plusDays(1).atTime(7,0)));
    }

    @Test
    void touchingShiftsDoNotOverlap() {
        assertFalse(night.overlaps(DutyTimes.on(date.plusDays(1), LocalTime.of(7,0), LocalTime.NOON)));
        assertTrue(night.overlaps(DutyTimes.on(date.plusDays(1), LocalTime.of(6,59), LocalTime.NOON)));
    }
}
