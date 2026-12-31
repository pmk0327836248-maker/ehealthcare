package com.ehealthcare.ehealthcare.common;

public final class AppConstants {

    private AppConstants() {}

    // 1. Vai trò & Trạng thái Tài khoản (UC16)
    public static final String ROLE_ADMIN = "Nhân viên quản lý";
    public static final String ROLE_DOCTOR = "Bác sĩ";
    public static final String ROLE_PHARMACY = "Nhân viên quầy thuốc & Thu ngân";

    public static final String TK_HOAT_DONG = "Hoạt động";
    public static final String TK_BI_KHOA = "Bị khóa";

    // 2. Danh mục & Bác sĩ
    public static final String CA_DANG_AP_DUNG = "Đang áp dụng";
    public static final String CA_NGUNG_AP_DUNG = "Ngừng áp dụng";

    public static final String DM_DANG_SU_DUNG = "Đang sử dụng";
    public static final String DM_NGUNG_SU_DUNG = "Ngừng sử dụng";

    public static final String BS_DANG_LAM_VIEC = "Đang làm việc";
    public static final String BS_TAM_NGHI = "Tạm nghỉ";

    public static final String MA_BH_KHONG_BAO_HIEM = "KBH";
    public static final String THE_DANG_HIEU_LUC = "Đang hiệu lực";
    public static final String THE_HET_HIEU_LUC = "Hết hiệu lực";

    // 3. Hàng đợi khám (LuotDangKy)
    public static final String LUOT_CHO_KHAM = "Chờ khám";
    public static final String LUOT_DANG_KHAM = "Đang khám";
    public static final String LUOT_DA_KHAM = "Đã khám";
    public static final String LUOT_VANG_MAT = "Vắng mặt";

    // 4. Phiếu khám, Đơn thuốc & Hóa đơn
    public static final String DON_KHONG_CO_DON = "Không có đơn";
    public static final String DON_CHO_THANH_TOAN = "Chờ thanh toán";
    public static final String DON_CHO_PHAT_THUOC = "Chờ phát thuốc";
    public static final String DON_TAM_DUNG_XAC_NHAN = "Tạm dừng xác nhận";
    public static final String DON_DA_PHAT_THUOC = "Đã phát thuốc";

    public static final String UONG_TRUOC_AN = "Trước khi ăn";
    public static final String UONG_SAU_AN = "Sau khi ăn";

    public static final String HD_CHUA_THANH_TOAN = "Chưa thanh toán";
    public static final String HD_DA_THANH_TOAN = "Đã thanh toán";

    // 5. Nhật ký hệ thống (Audit Log - BR20 - Khớp chặt CHECK SQL)
    public static final String LOG_LAP_PHIEU_KHAM = "Lập phiếu khám";
    public static final String LOG_KE_DON_THUOC = "Kê đơn thuốc";
    public static final String LOG_THANH_TOAN = "Thanh toán hóa đơn";
    public static final String LOG_PHAT_THUOC = "Xác nhận cấp phát thuốc";
    public static final String LOG_BAO_DON_BAT_THUONG = "Báo đơn thuốc bất thường";
    public static final String LOG_CAP_NHAT_DANH_MUC = "Cập nhật danh mục";
    public static final String LOG_DOI_TRANG_THAI_DM = "Đổi trạng thái danh mục";
    public static final String LOG_CAU_HINH_HE_THONG = "Cập nhật cấu hình hệ thống";

    public static final String OBJ_PHIEU_KHAM = "PhieuKham";
    public static final String OBJ_CHI_TIET_DON_THUOC = "ChiTietDonThuoc";
    public static final String OBJ_HOA_DON = "HoaDon";
    public static final String OBJ_THUOC = "Thuoc";
    public static final String OBJ_CHUYEN_KHOA = "ChuyenKhoa";
    public static final String OBJ_CA_TRUC = "CaTruc";
    public static final String OBJ_LOAI_BAO_HIEM = "LoaiBaoHiem";
}