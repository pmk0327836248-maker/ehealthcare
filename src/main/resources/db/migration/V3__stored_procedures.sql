-- 1. Cấp STT mới khóa theo MaLichTruc (UC08 - chống trùng khi nhiều Kiosk bấm cùng lúc)
CREATE OR ALTER PROCEDURE sp_CapSoThuTu
    @MaBenhNhan VARCHAR(15),
    @MaLichTruc INT,
    @MaLuotDK   INT OUTPUT,
    @SoThuTuMoi INT OUTPUT
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    BEGIN TRY
        BEGIN TRAN;

        SELECT @SoThuTuMoi = ISNULL(MAX(SoThuTu), 0) + 1
        FROM LuotDangKy WITH (UPDLOCK, HOLDLOCK)
        WHERE MaLichTruc = @MaLichTruc;

        INSERT INTO LuotDangKy (MaBenhNhan, MaLichTruc, SoThuTu, TrangThai)
        VALUES (@MaBenhNhan, @MaLichTruc, @SoThuTuMoi, N'Chờ khám');

        SET @MaLuotDK = SCOPE_IDENTITY();

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END;
GO

-- 2. Xác nhận cấp phát thuốc, trừ kho 1 lần & ghi NhatKyHeThong (UC15 - nhánh chính)
CREATE OR ALTER PROCEDURE sp_PhatThuocVaTruKho
    @MaPhieuKham VARCHAR(25),
    @MaNhanVien  VARCHAR(15)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    BEGIN TRY
        BEGIN TRAN;

        -- Khóa dòng PhieuKham và kiểm tra đủ 2 điều kiện: Đã thanh toán + Chờ phát thuốc
        IF NOT EXISTS (
            SELECT 1
            FROM PhieuKham pk WITH (UPDLOCK, HOLDLOCK)
            JOIN HoaDon hd ON pk.MaPhieuKham = hd.MaPhieuKham
            WHERE pk.MaPhieuKham = @MaPhieuKham
              AND hd.TrangThai = N'Đã thanh toán'
              AND pk.TrangThaiDon = N'Chờ phát thuốc'
        )
        BEGIN
            THROW 50001, N'Phiếu khám chưa thanh toán, đang tạm dừng xác nhận hoặc đã phát thuốc.', 1;
        END

        -- Kiểm tra đủ tồn kho cho toàn bộ thuốc trong đơn
        IF EXISTS (
            SELECT 1
            FROM ChiTietDonThuoc ct
            JOIN Thuoc t WITH (UPDLOCK, HOLDLOCK) ON ct.MaThuoc = t.MaThuoc
            WHERE ct.MaPhieuKham = @MaPhieuKham
              AND t.SoLuongTon < ct.TongSoLuong
        )
        BEGIN
            THROW 50002, N'Không đủ số lượng tồn kho cho một hoặc nhiều loại thuốc trong đơn.', 1;
        END

        -- Bước A: Trừ tồn kho nguyên tử (BR18)
        UPDATE t
        SET t.SoLuongTon = t.SoLuongTon - ct.TongSoLuong
        FROM Thuoc t
        JOIN ChiTietDonThuoc ct ON t.MaThuoc = ct.MaThuoc
        WHERE ct.MaPhieuKham = @MaPhieuKham;

        -- Bước B: Cập nhật trạng thái phiếu khám
        UPDATE PhieuKham
        SET TrangThaiDon      = N'Đã phát thuốc',
            MaNhanVien        = @MaNhanVien,
            ThoiGianPhatThuoc = GETDATE()
        WHERE MaPhieuKham = @MaPhieuKham;

        -- Bước C: Ghi nhật ký kiểm toán (BR20 - khớp CHECK bảng NhatKyHeThong)
        INSERT INTO NhatKyHeThong (
            MaNhanVien, HanhDong, DoiTuong, MaDoiTuong, GiaTriCu, GiaTriMoi, GhiChu
        )
        VALUES (
            @MaNhanVien,
            N'Xác nhận cấp phát thuốc',
            N'PhieuKham',
            @MaPhieuKham,
            N'TrangThaiDon: Chờ phát thuốc',
            N'TrangThaiDon: Đã phát thuốc',
            N'Đã trừ tồn kho theo đơn'
        );

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END;
GO

-- 3. Báo đơn thuốc bất thường, tạm dừng phát thuốc & ghi NhatKyHeThong (UC15 - nhánh BR19)
CREATE OR ALTER PROCEDURE sp_BaoDonBatThuong
    @MaPhieuKham   VARCHAR(25),
    @MaNhanVien    VARCHAR(15),
    @LyDoBatThuong NVARCHAR(500)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    IF @LyDoBatThuong IS NULL OR LTRIM(RTRIM(@LyDoBatThuong)) = N''
    BEGIN
        THROW 50003, N'Bắt buộc nhập lý do khi báo đơn thuốc bất thường.', 1;
    END

    BEGIN TRY
        BEGIN TRAN;

        -- Chỉ cho phép báo bất thường đối với phiếu đã thanh toán và đang chờ phát thuốc
        IF NOT EXISTS (
            SELECT 1
            FROM PhieuKham pk WITH (UPDLOCK, HOLDLOCK)
            JOIN HoaDon hd ON pk.MaPhieuKham = hd.MaPhieuKham
            WHERE pk.MaPhieuKham = @MaPhieuKham
              AND hd.TrangThai = N'Đã thanh toán'
              AND pk.TrangThaiDon = N'Chờ phát thuốc'
        )
        BEGIN
            THROW 50004, N'Chỉ được báo bất thường cho đơn thuốc đã thanh toán và đang chờ phát thuốc.', 1;
        END

        -- Bước A: Khóa đơn sang trạng thái 'Tạm dừng xác nhận'
        UPDATE PhieuKham
        SET TrangThaiDon  = N'Tạm dừng xác nhận',
            LyDoBatThuong = @LyDoBatThuong
        WHERE MaPhieuKham = @MaPhieuKham;

        -- Bước B: Ghi nhật ký kiểm toán tách biệt (BR20 - đối tượng là PhieuKham)
        INSERT INTO NhatKyHeThong (
            MaNhanVien, HanhDong, DoiTuong, MaDoiTuong, GiaTriCu, GiaTriMoi, GhiChu
        )
        VALUES (
            @MaNhanVien,
            N'Báo đơn thuốc bất thường',
            N'PhieuKham',
            @MaPhieuKham,
            N'TrangThaiDon: Chờ phát thuốc',
            N'TrangThaiDon: Tạm dừng xác nhận',
            LEFT(@LyDoBatThuong, 255)
        );

        COMMIT TRAN;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK TRAN;
        THROW;
    END CATCH
END;
GO