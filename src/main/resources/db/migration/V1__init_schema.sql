-- ==================== TẦNG 1: DANH MỤC NỀN ====================

-- 1. Bảng CaTruc
CREATE TABLE CaTruc (
    MaCaTruc    VARCHAR(10)   NOT NULL PRIMARY KEY,
    TenCaTruc   NVARCHAR(50)  NOT NULL,
    GioBatDau   TIME          NOT NULL,
    GioKetThuc  TIME          NOT NULL,
    ThuTu       INT           NOT NULL CHECK (ThuTu >= 1),
    TrangThai   NVARCHAR(30)  NOT NULL DEFAULT N'Đang áp dụng'
                CHECK (TrangThai IN (N'Đang áp dụng', N'Ngừng áp dụng'))
);

-- 2. Bảng LoaiBaoHiem (Khóa cứng gói KBH luôn bằng 0)
CREATE TABLE LoaiBaoHiem (
    MaLoaiBH      VARCHAR(10)    NOT NULL PRIMARY KEY,
    TenLoaiBH     NVARCHAR(100)  NOT NULL UNIQUE,
    PhiHangThang  DECIMAL(18,0)  NOT NULL CHECK (PhiHangThang >= 0),
    TyLeChiTra    DECIMAL(5,2)   NOT NULL CHECK (TyLeChiTra BETWEEN 0 AND 100),
    MucToiDa      DECIMAL(18,0)  NOT NULL CHECK (MucToiDa >= 0),
    CONSTRAINT CK_LoaiBH_KhoaKBH CHECK (
        MaLoaiBH <> 'KBH' OR (PhiHangThang = 0 AND TyLeChiTra = 0 AND MucToiDa = 0)
    )
);

-- 3. Bảng ChuyenKhoa
CREATE TABLE ChuyenKhoa (
    MaChuyenKhoa   VARCHAR(10)    NOT NULL PRIMARY KEY,
    TenChuyenKhoa  NVARCHAR(100)  NOT NULL UNIQUE,
    DonGiaKham     DECIMAL(18,0)  NOT NULL CHECK (DonGiaKham >= 0),
    TrangThai      NVARCHAR(30)   NOT NULL DEFAULT N'Đang sử dụng'
                   CHECK (TrangThai IN (N'Đang sử dụng', N'Ngừng sử dụng'))
);

-- 4. Bảng TaiKhoanNhanVien
CREATE TABLE TaiKhoanNhanVien (
    MaNhanVien   VARCHAR(15)    NOT NULL PRIMARY KEY,
    TenDangNhap  VARCHAR(50)    NOT NULL UNIQUE,
    MatKhauHash  VARCHAR(255)   NOT NULL,
    HoTen        NVARCHAR(100)  NOT NULL,
    VaiTro       NVARCHAR(50)   NOT NULL
                 CHECK (VaiTro IN (
                     N'Nhân viên quản lý',
                     N'Bác sĩ',
                     N'Nhân viên quầy thuốc & Thu ngân'
                 )),
    TrangThai    NVARCHAR(30)   NOT NULL DEFAULT N'Hoạt động'
                 CHECK (TrangThai IN (N'Hoạt động', N'Bị khóa'))
);

-- 5. Bảng Thuoc
CREATE TABLE Thuoc (
    MaThuoc     VARCHAR(15)    NOT NULL PRIMARY KEY,
    TenThuoc    NVARCHAR(150)  NOT NULL UNIQUE,
    DonViTinh   NVARCHAR(30)   NOT NULL,
    DonGia      DECIMAL(18,0)  NOT NULL CHECK (DonGia >= 0),
    SoLuongTon  INT            NOT NULL CHECK (SoLuongTon >= 0),
    TrangThai   NVARCHAR(30)   NOT NULL DEFAULT N'Đang sử dụng'
                CHECK (TrangThai IN (N'Đang sử dụng', N'Ngừng sử dụng'))
);

-- ==================== TẦNG 2: CHỦ THỂ & NHẬT KÝ ====================

-- 6. Bảng BenhNhan
CREATE TABLE BenhNhan (
    MaBenhNhan   VARCHAR(15)    NOT NULL PRIMARY KEY,
    HoTen        NVARCHAR(100)  NOT NULL,
    NgaySinh     DATE           NOT NULL,
    GioiTinh     NVARCHAR(10)   NOT NULL CHECK (GioiTinh IN (N'Nam', N'Nữ')),
    DiaChi       NVARCHAR(255)  NOT NULL,
    SDTBenhNhan  VARCHAR(15)    NOT NULL,
    SDTNguoiNha  VARCHAR(15)    NOT NULL,
    NhomMau      VARCHAR(5)     NOT NULL CHECK (NhomMau IN ('A', 'B', 'AB', 'O')),
    YeuToRh      VARCHAR(5)     NOT NULL CHECK (YeuToRh IN ('Rh+', 'Rh-'))
);

-- 7. Bảng TheBaoHiem (Quan hệ 1-1 với BenhNhan)
CREATE TABLE TheBaoHiem (
    MaTheTu     VARCHAR(30)   NOT NULL PRIMARY KEY,
    MaBenhNhan  VARCHAR(15)   NOT NULL UNIQUE,
    MaLoaiBH    VARCHAR(10)   NOT NULL,
    NgayCap     DATE          NOT NULL,
    NgayHetHan  DATE          NOT NULL,
    TrangThai   NVARCHAR(30)  NOT NULL DEFAULT N'Đang hiệu lực'
                CHECK (TrangThai IN (N'Đang hiệu lực', N'Hết hiệu lực')),
    CONSTRAINT CK_TheBH_Han      CHECK (NgayHetHan >= NgayCap),
    CONSTRAINT FK_TheBH_BenhNhan FOREIGN KEY (MaBenhNhan) REFERENCES BenhNhan(MaBenhNhan),
    CONSTRAINT FK_TheBH_LoaiBH   FOREIGN KEY (MaLoaiBH)   REFERENCES LoaiBaoHiem(MaLoaiBH)
);

-- 8. Bảng BacSi
CREATE TABLE BacSi (
    MaBacSi          VARCHAR(15)    NOT NULL PRIMARY KEY,
    MaNhanVien       VARCHAR(15)    NULL,
    HoTen            NVARCHAR(100)  NOT NULL,
    TrinhDo          NVARCHAR(50)   NOT NULL,
    MaChuyenKhoa     VARCHAR(10)    NOT NULL,
    PhongMacDinh     VARCHAR(15)    NOT NULL,
    SoDienThoai      VARCHAR(15)    NOT NULL,
    EmailNoiBo       VARCHAR(100)   NULL,
    GhiChuChuyenMon  NVARCHAR(255)  NULL,
    TrangThai        NVARCHAR(30)   NOT NULL DEFAULT N'Đang làm việc'
                     CHECK (TrangThai IN (N'Đang làm việc', N'Tạm nghỉ')),
    CONSTRAINT FK_BacSi_TaiKhoan   FOREIGN KEY (MaNhanVien)   REFERENCES TaiKhoanNhanVien(MaNhanVien),
    CONSTRAINT FK_BacSi_ChuyenKhoa FOREIGN KEY (MaChuyenKhoa) REFERENCES ChuyenKhoa(MaChuyenKhoa)
);

-- Filtered Unique Index: cho phép nhiều bác sĩ chưa gán tài khoản (NULL), nhưng đã gán thì duy nhất 1-1
CREATE UNIQUE INDEX UX_BacSi_MaNhanVien
ON BacSi(MaNhanVien)
WHERE MaNhanVien IS NOT NULL;

-- 9. Bảng HoSoSucKhoe
CREATE TABLE HoSoSucKhoe (
    MaHoSoSK    INT            IDENTITY(1,1) NOT NULL PRIMARY KEY,
    MaBenhNhan  VARCHAR(15)    NOT NULL,
    NamCapNhat  INT            NOT NULL,
    NgayDo      DATE           NOT NULL,
    ChieuCao    DECIMAL(5,2)   NOT NULL CHECK (ChieuCao > 0),
    CanNang     DECIMAL(5,2)   NOT NULL CHECK (CanNang > 0),
    NhipTim     INT            NOT NULL CHECK (NhipTim > 0),
    GhiChu      NVARCHAR(255)  NULL,
    MaNhanVien  VARCHAR(15)    NOT NULL,
    CONSTRAINT FK_HoSoSK_BenhNhan FOREIGN KEY (MaBenhNhan) REFERENCES BenhNhan(MaBenhNhan),
    CONSTRAINT FK_HoSoSK_NhanVien FOREIGN KEY (MaNhanVien) REFERENCES TaiKhoanNhanVien(MaNhanVien)
);

-- 10. Bảng NhatKyHeThong (Đã siết chặt CHECK cho HanhDong & DoiTuong theo góp ý giảng viên)
CREATE TABLE NhatKyHeThong (
    MaLog       INT            IDENTITY(1,1) NOT NULL PRIMARY KEY,
    MaNhanVien  VARCHAR(15)    NOT NULL,
    HanhDong    NVARCHAR(100)  NOT NULL
                CHECK (HanhDong IN (
                    N'Lập phiếu khám',
                    N'Kê đơn thuốc',
                    N'Thanh toán hóa đơn',
                    N'Xác nhận cấp phát thuốc',
                    N'Báo đơn thuốc bất thường',
                    N'Cập nhật danh mục',
                    N'Đổi trạng thái danh mục',
                    N'Cập nhật cấu hình hệ thống'
                )),
    DoiTuong    NVARCHAR(50)   NOT NULL
                CHECK (DoiTuong IN (
                    N'PhieuKham',
                    N'ChiTietDonThuoc',
                    N'HoaDon',
                    N'Thuoc',
                    N'ChuyenKhoa',
                    N'CaTruc',
                    N'LoaiBaoHiem'
                )),
    MaDoiTuong  VARCHAR(30)    NOT NULL,
    ThoiDiem    DATETIME       NOT NULL DEFAULT GETDATE(),
    GiaTriCu    NVARCHAR(MAX)  NULL,
    GiaTriMoi   NVARCHAR(MAX)  NULL,
    GhiChu      NVARCHAR(255)  NULL,
    CONSTRAINT FK_NhatKy_NhanVien FOREIGN KEY (MaNhanVien) REFERENCES TaiKhoanNhanVien(MaNhanVien)
);

-- ==================== TẦNG 3: VẬN HÀNH KHÁM BỆNH ====================

-- 11. Bảng LichTruc (Chống trùng bác sĩ & phòng khám cùng ngày/ca)
CREATE TABLE LichTruc (
    MaLichTruc   INT          IDENTITY(1,1) NOT NULL PRIMARY KEY,
    NgayTruc     DATE         NOT NULL,
    MaCaTruc     VARCHAR(10)  NOT NULL,
    MaBacSi      VARCHAR(15)  NOT NULL,
    MaPhongKham  VARCHAR(15)  NOT NULL,
    CONSTRAINT FK_LichTruc_BacSi       FOREIGN KEY (MaBacSi)  REFERENCES BacSi(MaBacSi),
    CONSTRAINT FK_LichTruc_Ca          FOREIGN KEY (MaCaTruc) REFERENCES CaTruc(MaCaTruc),
    CONSTRAINT UQ_LichTruc_NgayCaBS    UNIQUE (NgayTruc, MaCaTruc, MaBacSi),
    CONSTRAINT UQ_LichTruc_NgayCaPhong UNIQUE (NgayTruc, MaCaTruc, MaPhongKham)
);

-- 12. Bảng LuotDangKy
CREATE TABLE LuotDangKy (
    MaLuotDK        INT           IDENTITY(1,1) NOT NULL PRIMARY KEY,
    MaBenhNhan      VARCHAR(15)   NOT NULL,
    MaLichTruc      INT           NOT NULL,
    SoThuTu         INT           NOT NULL CHECK (SoThuTu > 0),
    ThoiGianDangKy  DATETIME      NOT NULL DEFAULT GETDATE(),
    TrangThai       NVARCHAR(30)  NOT NULL DEFAULT N'Chờ khám'
                    CHECK (TrangThai IN (N'Chờ khám', N'Đang khám', N'Đã khám', N'Vắng mặt')),
    CONSTRAINT UQ_LuotDK_LichSTT  UNIQUE (MaLichTruc, SoThuTu),
    CONSTRAINT FK_LuotDK_BenhNhan FOREIGN KEY (MaBenhNhan) REFERENCES BenhNhan(MaBenhNhan),
    CONSTRAINT FK_LuotDK_LichTruc FOREIGN KEY (MaLichTruc) REFERENCES LichTruc(MaLichTruc)
);

-- 13. Bảng PhieuKham
CREATE TABLE PhieuKham (
    MaPhieuKham            VARCHAR(25)    NOT NULL PRIMARY KEY,
    MaLuotDK               INT            NOT NULL UNIQUE,
    MaBenhNhan             VARCHAR(15)    NOT NULL,
    MaBacSi                VARCHAR(15)    NOT NULL,
    MaChuyenKhoa           VARCHAR(10)    NOT NULL,
    NgayGioKham            DATETIME       NOT NULL DEFAULT GETDATE(),
    TrieuChung             NVARCHAR(500)  NULL,
    ChanDoan               NVARCHAR(500)  NOT NULL,
    DonGiaKhamTaiThoiDiem  DECIMAL(18,0)  NOT NULL CHECK (DonGiaKhamTaiThoiDiem >= 0),
    TrangThaiDon           NVARCHAR(30)   NOT NULL
                           CHECK (TrangThaiDon IN (
                               N'Không có đơn',
                               N'Chờ thanh toán',
                               N'Chờ phát thuốc',
                               N'Tạm dừng xác nhận',
                               N'Đã phát thuốc'
                           )),
    LyDoBatThuong          NVARCHAR(500)  NULL,
    MaNhanVien             VARCHAR(15)    NULL,
    ThoiGianPhatThuoc      DATETIME       NULL,
    CONSTRAINT FK_PhieuKham_LuotDK     FOREIGN KEY (MaLuotDK)     REFERENCES LuotDangKy(MaLuotDK),
    CONSTRAINT FK_PhieuKham_BenhNhan   FOREIGN KEY (MaBenhNhan)   REFERENCES BenhNhan(MaBenhNhan),
    CONSTRAINT FK_PhieuKham_BacSi      FOREIGN KEY (MaBacSi)      REFERENCES BacSi(MaBacSi),
    CONSTRAINT FK_PhieuKham_ChuyenKhoa FOREIGN KEY (MaChuyenKhoa) REFERENCES ChuyenKhoa(MaChuyenKhoa),
    CONSTRAINT FK_PhieuKham_NVPhat     FOREIGN KEY (MaNhanVien)   REFERENCES TaiKhoanNhanVien(MaNhanVien)
);

-- ==================== TẦNG 4: ĐƠN THUỐC & THANH TOÁN ====================

-- 14. Bảng ChiTietDonThuoc (Hỗ trợ liều lẻ 0.5 viên - BR09)
CREATE TABLE ChiTietDonThuoc (
    MaCTDonThuoc       INT            IDENTITY(1,1) NOT NULL PRIMARY KEY,
    MaPhieuKham        VARCHAR(25)    NOT NULL,
    MaThuoc            VARCHAR(15)    NOT NULL,
    TongSoLuong        INT            NOT NULL CHECK (TongSoLuong > 0),
    LieuSang           DECIMAL(4,1)   NOT NULL DEFAULT 0 CHECK (LieuSang >= 0),
    LieuTrua           DECIMAL(4,1)   NOT NULL DEFAULT 0 CHECK (LieuTrua >= 0),
    LieuChieu          DECIMAL(4,1)   NOT NULL DEFAULT 0 CHECK (LieuChieu >= 0),
    LieuToi            DECIMAL(4,1)   NOT NULL DEFAULT 0 CHECK (LieuToi >= 0),
    ThoiDiemUong       NVARCHAR(30)   NOT NULL
                       CHECK (ThoiDiemUong IN (N'Trước khi ăn', N'Sau khi ăn')),
    DonGiaTaiThoiDiem  DECIMAL(18,0)  NOT NULL CHECK (DonGiaTaiThoiDiem >= 0),
    CONSTRAINT UQ_CTDT_PhieuThuoc  UNIQUE (MaPhieuKham, MaThuoc),
    CONSTRAINT CK_CTDT_TongLieu    CHECK (LieuSang + LieuTrua + LieuChieu + LieuToi > 0),
    CONSTRAINT FK_CTDT_PhieuKham   FOREIGN KEY (MaPhieuKham) REFERENCES PhieuKham(MaPhieuKham),
    CONSTRAINT FK_CTDT_Thuoc       FOREIGN KEY (MaThuoc)     REFERENCES Thuoc(MaThuoc)
);
-- 15. Bảng HoaDon (Đóng băng tỷ lệ/mức trần BH & kiểm tra đối khớp tiền)
CREATE TABLE HoaDon (
    MaHoaDon          VARCHAR(25)    NOT NULL PRIMARY KEY,
    MaPhieuKham       VARCHAR(25)    NOT NULL UNIQUE,
    MaNhanVien        VARCHAR(15)    NOT NULL,
    NgayThanhToan     DATETIME       NULL,
    TienKham          DECIMAL(18,0)  NOT NULL CHECK (TienKham >= 0),
    TienThuoc         DECIMAL(18,0)  NOT NULL DEFAULT 0 CHECK (TienThuoc >= 0),
    TongChiPhi        DECIMAL(18,0)  NOT NULL CHECK (TongChiPhi >= 0),
    MaLoaiBH          VARCHAR(10)    NOT NULL,
    TyLeChiTraApDung  DECIMAL(5,2)   NOT NULL CHECK (TyLeChiTraApDung BETWEEN 0 AND 100),
    MucToiDaApDung    DECIMAL(18,0)  NOT NULL CHECK (MucToiDaApDung >= 0),
    TienBHChiTra      DECIMAL(18,0)  NOT NULL CHECK (TienBHChiTra >= 0),
    TienBNThucThu     DECIMAL(18,0)  NOT NULL CHECK (TienBNThucThu >= 0),
    TrangThai         NVARCHAR(30)   NOT NULL
                      CHECK (TrangThai IN (N'Chưa thanh toán', N'Đã thanh toán')),
    CONSTRAINT CK_HoaDon_TongPhi   CHECK (TongChiPhi = TienKham + TienThuoc),
    CONSTRAINT CK_HoaDon_BHTra     CHECK (TienBHChiTra <= TongChiPhi),
    CONSTRAINT CK_HoaDon_ThucThu   CHECK (TienBNThucThu = TongChiPhi - TienBHChiTra),
    CONSTRAINT CK_HoaDon_NgayTT    CHECK (TrangThai <> N'Đã thanh toán' OR NgayThanhToan IS NOT NULL),
    CONSTRAINT FK_HoaDon_PhieuKham FOREIGN KEY (MaPhieuKham) REFERENCES PhieuKham(MaPhieuKham),
    CONSTRAINT FK_HoaDon_NhanVien  FOREIGN KEY (MaNhanVien)  REFERENCES TaiKhoanNhanVien(MaNhanVien),
    CONSTRAINT FK_HoaDon_LoaiBH    FOREIGN KEY (MaLoaiBH)    REFERENCES LoaiBaoHiem(MaLoaiBH)
);