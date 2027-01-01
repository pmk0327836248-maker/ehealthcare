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

    // =========================================================================
    // Nhóm hằng số có cấu trúc dùng cho phân hệ Quầy thuốc & AuditLogService (TV3)
    // Toàn bộ giá trị đều đồng bộ 100% với ràng buộc CHECK của V1__init_schema.sql
    // =========================================================================

    public static final class VaiTro {
        public static final String NV_QUAN_LY = ROLE_ADMIN;
        public static final String BAC_SI = ROLE_DOCTOR;
        public static final String NV_QUAY_THUOC = ROLE_PHARMACY;

        public static final String ROLE_QUAN_LY = "ROLE_ADMIN";
        public static final String ROLE_BAC_SI = "ROLE_DOCTOR";
        public static final String ROLE_QUAY_THUOC = "ROLE_PHARMACY";

        private VaiTro() {}
    }

    public static final class TrangThaiTaiKhoan {
        public static final String HOAT_DONG = TK_HOAT_DONG;
        public static final String BI_KHOA = TK_BI_KHOA;

        private TrangThaiTaiKhoan() {}
    }

    public static final class TrangThaiDanhMuc {
        public static final String DANG_SU_DUNG = DM_DANG_SU_DUNG;
        public static final String NGUNG_SU_DUNG = DM_NGUNG_SU_DUNG;

        private TrangThaiDanhMuc() {}
    }

    public static final class TrangThaiCaTruc {
        public static final String DANG_AP_DUNG = CA_DANG_AP_DUNG;
        public static final String NGUNG_AP_DUNG = CA_NGUNG_AP_DUNG;

        private TrangThaiCaTruc() {}
    }

    public static final class TrangThaiTheBH {
        public static final String DANG_HIEU_LUC = THE_DANG_HIEU_LUC;
        public static final String HET_HIEU_LUC = THE_HET_HIEU_LUC;

        private TrangThaiTheBH() {}
    }

    public static final class MaLoaiBH {
        public static final String LOAI_1 = "BH1";
        public static final String LOAI_2 = "BH2";
        public static final String KHONG_BH = MA_BH_KHONG_BAO_HIEM;

        private MaLoaiBH() {}
    }

    public static final class TrangThaiBacSi {
        public static final String DANG_LAM_VIEC = BS_DANG_LAM_VIEC;
        public static final String TAM_NGHI = BS_TAM_NGHI;

        private TrangThaiBacSi() {}
    }

    public static final class TrangThaiLuotDK {
        public static final String CHO_KHAM = LUOT_CHO_KHAM;
        public static final String DANG_KHAM = LUOT_DANG_KHAM;
        public static final String DA_KHAM = LUOT_DA_KHAM;
        public static final String VANG_MAT = LUOT_VANG_MAT;

        private TrangThaiLuotDK() {}
    }

    public static final class TrangThaiDon {
        public static final String KHONG_CO_DON = DON_KHONG_CO_DON;
        public static final String CHO_THANH_TOAN = DON_CHO_THANH_TOAN;
        public static final String CHO_PHAT_THUOC = DON_CHO_PHAT_THUOC;
        public static final String TAM_DUNG_XAC_NHAN = DON_TAM_DUNG_XAC_NHAN;
        public static final String DA_PHAT_THUOC = DON_DA_PHAT_THUOC;

        private TrangThaiDon() {}
    }

    public static final class TrangThaiHoaDon {
        public static final String CHUA_THANH_TOAN = HD_CHUA_THANH_TOAN;
        public static final String DA_THANH_TOAN = HD_DA_THANH_TOAN;

        private TrangThaiHoaDon() {}
    }

    public static final class ThoiDiemUong {
        public static final String TRUOC_KHI_AN = UONG_TRUOC_AN;
        public static final String SAU_KHI_AN = UONG_SAU_AN;

        private ThoiDiemUong() {}
    }

    public static final class NguongTonKho {
        public static final int HET_HANG = 0;
        public static final int SAP_HET_TOI_DA = 20;

        private NguongTonKho() {}
    }

    public static final class AuditDoiTuong {
        public static final String CHUYEN_KHOA = OBJ_CHUYEN_KHOA;
        public static final String THUOC = OBJ_THUOC;
        public static final String CA_TRUC = OBJ_CA_TRUC;
        public static final String LOAI_BAO_HIEM = OBJ_LOAI_BAO_HIEM;
        public static final String PHIEU_KHAM = OBJ_PHIEU_KHAM;
        public static final String CHI_TIET_DON_THUOC = OBJ_CHI_TIET_DON_THUOC;
        public static final String HOA_DON = OBJ_HOA_DON;

        private AuditDoiTuong() {}
    }

    public static final class AuditHanhDong {
        // UC04: Danh mục Chuyên khoa & Thuốc
        public static final String UC04_THEM_CHUYEN_KHOA = LOG_CAP_NHAT_DANH_MUC;
        public static final String UC04_SUA_CHUYEN_KHOA = LOG_CAP_NHAT_DANH_MUC;
        public static final String UC04_DOI_TRANG_THAI_CHUYEN_KHOA = LOG_DOI_TRANG_THAI_DM;
        public static final String UC04_THEM_THUOC = LOG_CAP_NHAT_DANH_MUC;
        public static final String UC04_SUA_THUOC = LOG_CAP_NHAT_DANH_MUC;
        public static final String UC04_NHAP_KHO_THUOC = LOG_CAP_NHAT_DANH_MUC;
        public static final String UC04_DOI_TRANG_THAI_THUOC = LOG_DOI_TRANG_THAI_DM;

        // UC05: Cấu hình quy định hệ thống (M12)
        public static final String UC05_LUU_CAU_HINH_CA_TRUC = LOG_CAU_HINH_HE_THONG;
        public static final String UC05_LUU_CAU_HINH_BAO_HIEM = LOG_CAU_HINH_HE_THONG;
        public static final String UC05_LUU_CAU_HINH_HE_THONG = LOG_CAU_HINH_HE_THONG;

        // UC10: Lập / Sửa phiếu khám bệnh
        public static final String UC10_LAP_PHIEU_KHAM = LOG_LAP_PHIEU_KHAM;
        public static final String UC10_SUA_PHIEU_KHAM = LOG_LAP_PHIEU_KHAM;

        // UC11: Kê đơn thuốc / Điều chỉnh đơn thuốc
        public static final String UC11_KE_DON_THUOC = LOG_KE_DON_THUOC;
        public static final String UC11_SUA_DON_THUOC = LOG_KE_DON_THUOC;

        // UC14: Thanh toán & lập hóa đơn
        public static final String UC14_THANH_TOAN_HOA_DON = LOG_THANH_TOAN;

        // UC15: Cấp phát thuốc & Báo đơn bất thường (BR18, BR19)
        public static final String UC15_PHAT_THUOC_TRU_KHO = LOG_PHAT_THUOC;
        public static final String UC15_BAO_DON_BAT_THUONG = LOG_BAO_DON_BAT_THUONG;

        private AuditHanhDong() {}
    }
}
