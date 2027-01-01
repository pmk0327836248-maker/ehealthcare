package com.ehealthcare.ehealthcare.service.kiosk;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class KioskGreetingHelperTest {

    private final KioskGreetingHelper helper = new KioskGreetingHelper();
    private final LocalDate refDate = LocalDate.of(2026, 11, 30);

    @Test
    @DisplayName("Cận biên 15 tuổi (QĐ3/BR17): 14t364d -> Cháu, đúng 15 tuổi -> Anh/Chị")
    void age15BoundarySalutation() {
        LocalDate oneDayBefore15 = LocalDate.of(2011, 12, 1);
        assertEquals(14, helper.calculateExactAge(oneDayBefore15, refDate));
        assertEquals("Xin chào Cháu Trần Minh Khôi (14 tuổi)",
                helper.buildGreeting("Trần Minh Khôi", oneDayBefore15, "Nam", refDate));

        LocalDate exact15 = LocalDate.of(2011, 11, 30);
        assertEquals(15, helper.calculateExactAge(exact15, refDate));
        assertEquals("Xin chào Anh Nguyễn Văn An (15 tuổi)",
                helper.buildGreeting("Nguyễn Văn An", exact15, "Nam", refDate));
        assertEquals("Xin chào Chị Lê Thị Bình (15 tuổi)",
                helper.buildGreeting("Lê Thị Bình", exact15, "Nữ", refDate));
    }

    @Test
    @DisplayName("Cận biên 60 tuổi (QĐ3/BR17): 59t364d -> Anh/Chị, đúng 60 tuổi -> Ông/Bà")
    void age60BoundarySalutation() {
        LocalDate oneDayBefore60 = LocalDate.of(1966, 12, 1);
        assertEquals(59, helper.calculateExactAge(oneDayBefore60, refDate));
        assertEquals("Xin chào Chị Phạm Thị Hoa (59 tuổi)",
                helper.buildGreeting("Phạm Thị Hoa", oneDayBefore60, "Nữ", refDate));

        LocalDate exact60 = LocalDate.of(1966, 11, 30);
        assertEquals(60, helper.calculateExactAge(exact60, refDate));
        assertEquals("Xin chào Ông Trần Văn Hùng (60 tuổi)",
                helper.buildGreeting("Trần Văn Hùng", exact60, "Nam", refDate));
        assertEquals("Xin chào Bà Nguyễn Thị Mai (60 tuổi)",
                helper.buildGreeting("Nguyễn Thị Mai", exact60, "Nữ", refDate));
    }
}
