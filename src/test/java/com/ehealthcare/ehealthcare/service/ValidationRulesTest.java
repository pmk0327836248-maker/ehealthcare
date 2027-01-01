package com.ehealthcare.ehealthcare.service;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.clinic.PrescriptionItemRequest;
import com.ehealthcare.ehealthcare.service.clinic.ClinicExamService;
import com.ehealthcare.ehealthcare.service.kiosk.KioskGreetingHelper;
import com.ehealthcare.ehealthcare.service.patient.PatientProfileService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidationRulesTest {

    private final PatientProfileService patientService = new PatientProfileService(null, null, null, null, null);
    private final ClinicExamService examService = new ClinicExamService(
            null, null, null, null, null, new KioskGreetingHelper(), null);

    @Test
    @DisplayName("BR01: Kiểm tra bắt buộc cặp SĐT bệnh nhân và SĐT người nhà")
    void validatesBr01Phones() {
        assertDoesNotThrow(() -> patientService.validatePhonePair("0912345678", "0987654321"));
        assertThrows(BusinessException.class, () -> patientService.validatePhonePair("0912345678", ""));
        assertThrows(BusinessException.class, () -> patientService.validatePhonePair("12345", "0987654321"));
    }

    @Test
    @DisplayName("M09a/M09b: Kiểm tra ngưỡng sinh lý hợp lý")
    void validatesPhysiologicalThresholds() {
        assertDoesNotThrow(() -> patientService.validatePhysiologicalMetrics(
                new BigDecimal("172.0"), new BigDecimal("68.5"), 74));
        assertThrows(BusinessException.class, () -> patientService.validatePhysiologicalMetrics(
                new BigDecimal("10.0"), new BigDecimal("68.5"), 74));
        assertThrows(BusinessException.class, () -> patientService.validatePhysiologicalMetrics(
                new BigDecimal("172.0"), new BigDecimal("-5.0"), 74));
        assertThrows(BusinessException.class, () -> patientService.validatePhysiologicalMetrics(
                new BigDecimal("172.0"), new BigDecimal("68.5"), 320));
    }

    @Test
    @DisplayName("BR09: Chấp nhận liều lẻ 0.5 và chặn SL <= 0, tổng 4 buổi = 0, sai bước 0.5, thiếu Trước/Sau ăn")
    void validatesBr09PrescriptionRules() {
        PrescriptionItemRequest valid = buildRx("TH01", 10, "0.5", "0", "0.5", "0", AppConstants.UONG_SAU_AN);
        assertDoesNotThrow(() -> examService.validatePrescriptionItems(List.of(valid)));

        BusinessException exStep = assertThrows(BusinessException.class, () -> examService.validatePrescriptionItems(
                List.of(buildRx("TH01", 10, "0.3", "0", "0", "0", AppConstants.UONG_SAU_AN))));
        assertEquals("BR09_INVALID_HALF_STEP", exStep.getErrorCode());

        BusinessException exZero = assertThrows(BusinessException.class, () -> examService.validatePrescriptionItems(
                List.of(buildRx("TH01", 10, "0", "0", "0", "0", AppConstants.UONG_TRUOC_AN))));
        assertEquals("BR09_ZERO_DOSAGE", exZero.getErrorCode());

        BusinessException exQty = assertThrows(BusinessException.class, () -> examService.validatePrescriptionItems(
                List.of(buildRx("TH01", 0, "1", "0", "1", "0", AppConstants.UONG_TRUOC_AN))));
        assertEquals("BR09_INVALID_QUANTITY", exQty.getErrorCode());

        BusinessException exMeal = assertThrows(BusinessException.class, () -> examService.validatePrescriptionItems(
                List.of(buildRx("TH01", 10, "1", "0", "1", "0", ""))));
        assertEquals("BR09_MEAL_TIMING_REQUIRED", exMeal.getErrorCode());
    }

    private PrescriptionItemRequest buildRx(String maThuoc, int sl,
                                            String s, String tr, String c, String t, String meal) {
        PrescriptionItemRequest req = new PrescriptionItemRequest();
        req.setMaThuoc(maThuoc);
        req.setTongSoLuong(sl);
        req.setLieuSang(new BigDecimal(s));
        req.setLieuTrua(new BigDecimal(tr));
        req.setLieuChieu(new BigDecimal(c));
        req.setLieuToi(new BigDecimal(t));
        req.setThoiDiemUong(meal);
        return req;
    }
}
