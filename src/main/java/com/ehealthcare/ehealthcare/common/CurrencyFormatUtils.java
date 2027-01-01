package com.ehealthcare.ehealthcare.common;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Tiện ích định dạng tiền tệ VNĐ (dấu chấm ngăn cách hàng nghìn) và liều thuốc DECIMAL(4,1).
 * Độc lập với Locale của hệ điều hành Windows/Linux.
 */
public final class CurrencyFormatUtils {

    private static final DecimalFormatSymbols VI_SYMBOLS;

    static {
        VI_SYMBOLS = new DecimalFormatSymbols(Locale.forLanguageTag("vi-VN"));
        VI_SYMBOLS.setGroupingSeparator('.');
        VI_SYMBOLS.setDecimalSeparator(',');
    }

    private CurrencyFormatUtils() {
    }

    /** VD: 150000 -> "150.000" */
    public static String formatNumber(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        DecimalFormat df = new DecimalFormat("#,##0", VI_SYMBOLS);
        return df.format(amount);
    }

    /** VD: 150000 -> "150.000 VNĐ" */
    public static String formatVnd(BigDecimal amount) {
        return formatNumber(amount) + " VNĐ";
    }

    /** VD: 4000 -> "4.000đ" */
    public static String formatDongShort(BigDecimal amount) {
        return formatNumber(amount) + "đ";
    }

    /** VD: 80.00 -> "80%", 50.50 -> "50,5%" */
    public static String formatPercent(BigDecimal rate) {
        if (rate == null) {
            return "0%";
        }
        BigDecimal normalized = rate.stripTrailingZeros();
        if (normalized.scale() <= 0) {
            return normalized.toPlainString() + "%";
        }
        return normalized.toPlainString().replace('.', ',') + "%";
    }

    /** VD: 1.0 -> "1", 0.0 -> "0", 0.5 -> "0.5", 1.5 -> "1.5" */
    public static String formatLieu(BigDecimal dose) {
        if (dose == null || dose.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        BigDecimal stripped = dose.stripTrailingZeros();
        if (stripped.scale() <= 0) {
            return stripped.toPlainString();
        }
        return stripped.toPlainString();
    }
}
