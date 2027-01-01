-- SSMS: dừng ứng dụng, chọn DB demo chuyên dụng, thay NULL bằng N'Tên_DB_demo' rồi chạy cả file.
-- XÓA toàn bộ dữ liệu nghiệp vụ, kể cả log và tài khoản trên DB đã xác nhận.
SET NOCOUNT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
SET ANSI_WARNINGS ON;
SET ANSI_PADDING ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET ARITHABORT ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
DECLARE @confirmDatabase sysname = NULL;
IF @confirmDatabase IS NULL OR DB_NAME() <> @confirmDatabase
    OR NOT EXISTS (SELECT 1 FROM sys.extended_properties
                   WHERE class=0 AND name=N'EHC_Demo' AND TRY_CONVERT(int,value)=1)
    THROW 51001, N'Sai tên CSDL xác nhận hoặc thiếu dấu EHC_Demo. Không xóa dữ liệu.', 1;

DECLARE @start datetime2 = SYSDATETIME();
BEGIN TRY
    BEGIN TRANSACTION;
    DELETE FROM HoaDon;
    DELETE FROM ChiTietDonThuoc;
    DELETE FROM PhieuKham;
    DELETE FROM LuotDangKy;
    DELETE FROM LichTruc;
    DELETE FROM HoSoSucKhoe;
    DELETE FROM TheBaoHiem;
    DELETE FROM BenhNhan;
    DELETE FROM BacSi;
    DELETE FROM NhatKyHeThong;
    DELETE FROM Thuoc;
    DELETE FROM ChuyenKhoa;
    DELETE FROM CaTruc;
    DELETE FROM LoaiBaoHiem;
    DELETE FROM TaiKhoanNhanVien;
    EXEC dbo.usp_SeedEhcDemo;
    EXEC dbo.usp_ApplyEhcDemoDefaults;
    COMMIT TRANSACTION;
    SELECT DATEDIFF(millisecond,@start,SYSDATETIME()) AS ThoiGianMs,
           (SELECT COUNT(*) FROM LichTruc) AS SoLich, (SELECT COUNT(*) FROM BenhNhan) AS SoBN;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
