package com.ehealthcare.ehealthcare.common;

/**
 * Ngoại lệ nghiệp vụ chuẩn có mã lỗi cho Kiosk (TV1), Hồ sơ bệnh nhân (TV1) và Phòng khám (TV2).
 */
public class BusinessException extends RuntimeException {

    private final String errorCode;

    public BusinessException(String message) {
        super(message);
        this.errorCode = "BUSINESS_ERROR";
    }

    public BusinessException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
