package com.ehealthcare.ehealthcare.service.kiosk;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Period;

/**
 * Tiện ích tính tuổi chuẩn xác đủ ngày–tháng–năm sinh và xác định danh xưng theo QĐ3 / BR17 / Flowchart 1.
 * <ul>
 *   <li>Dưới 15 tuổi: "Cháu"</li>
 *   <li>15–59 tuổi: "Anh" (Nam) / "Chị" (Nữ)</li>
 *   <li>Từ 60 tuổi trở lên: "Ông" (Nam) / "Bà" (Nữ)</li>
 * </ul>
 */
@Component
public class KioskGreetingHelper {

    public int calculateExactAge(LocalDate ngaySinh, LocalDate referenceDate) {
        if (ngaySinh == null || referenceDate == null || ngaySinh.isAfter(referenceDate)) {
            return 0;
        }
        return Period.between(ngaySinh, referenceDate).getYears();
    }

    public String resolveSalutation(int tuoi, String gioiTinh) {
        if (tuoi < 15) {
            return "Cháu";
        }
        boolean isMale = isMaleGender(gioiTinh);
        if (tuoi < 60) {
            return isMale ? "Anh" : "Chị";
        }
        return isMale ? "Ông" : "Bà";
    }

    public String buildGreeting(String hoTen, LocalDate ngaySinh, String gioiTinh, LocalDate referenceDate) {
        int tuoi = calculateExactAge(ngaySinh, referenceDate);
        String danhXung = resolveSalutation(tuoi, gioiTinh);
        return "Xin chào " + danhXung + " " + (hoTen != null ? hoTen.trim() : "") + " (" + tuoi + " tuổi)";
    }

    private boolean isMaleGender(String gioiTinh) {
        if (gioiTinh == null) {
            return false;
        }
        String normalized = gioiTinh.trim();
        return "Nam".equalsIgnoreCase(normalized) || "M".equalsIgnoreCase(normalized);
    }
}
