-- QĐ1 và Hình 3.29. Giữ checksum V4 đã bàn giao. Chỉ nâng cấp mẫu V4 nguyên bản.
CREATE OR ALTER PROCEDURE dbo.usp_ApplyEhcDemoDefaults
AS
BEGIN
    SET NOCOUNT ON;
    IF NOT EXISTS (SELECT 1 FROM sys.extended_properties
                   WHERE class=0 AND name=N'EHC_Demo' AND TRY_CONVERT(int,value)=1) RETURN;

    -- Không áp đè tham số đã được quản trị viên sửa, không cập nhật hóa đơn.
    UPDATE LoaiBaoHiem SET PhiHangThang=100000, TyLeChiTra=50
    WHERE MaLoaiBH='BH1' AND PhiHangThang=150000 AND TyLeChiTra=80 AND MucToiDa=500000
      AND NOT EXISTS (SELECT 1 FROM NhatKyHeThong WHERE DoiTuong='LoaiBaoHiem' AND MaDoiTuong='BH1');
    UPDATE LoaiBaoHiem SET PhiHangThang=300000, TyLeChiTra=80, MucToiDa=1000000
    WHERE MaLoaiBH='BH2' AND PhiHangThang=80000 AND TyLeChiTra=50 AND MucToiDa=250000
      AND NOT EXISTS (SELECT 1 FROM NhatKyHeThong WHERE DoiTuong='LoaiBaoHiem' AND MaDoiTuong='BH2');

    -- Chỉ sửa bộ lịch mẫu trống vừa nạp. Nếu đã vận hành, đổi giờ ở M12 để có phiên bản.
    DECLARE @today date = CAST(GETDATE() AS date);
    IF EXISTS (SELECT 1 FROM LuotDangKy) OR EXISTS (SELECT 1 FROM NhatKyHeThong WHERE DoiTuong='CaTruc')
       OR (SELECT COUNT(*) FROM CaTruc) <> 5 OR (SELECT COUNT(*) FROM LichTruc) <> 11
       OR EXISTS (SELECT 1 FROM LichTruc WHERE MaBacSi <> 'BS001' OR MaPhongKham <> 'P101'
           OR NOT (NgayTruc IN (@today, DATEADD(day,1,@today))
                   OR (NgayTruc=DATEADD(day,-1,@today) AND MaCaTruc='CA05'))) RETURN;

    DECLARE @times TABLE (id varchar(10), oldStart time, oldEnd time, newStart time, newEnd time);
    INSERT @times VALUES ('CA01','06:00','11:00','07:00','11:00'), ('CA02','11:00','13:00','11:00','14:00'),
      ('CA03','13:00','17:00','14:00','17:30'), ('CA04','17:00','22:00','17:30','21:00'),
      ('CA05','22:00','06:00','21:00','07:00');
    IF (SELECT COUNT(*) FROM CaTruc c JOIN @times t ON c.MaCaTruc=t.id
        WHERE c.GioBatDau=t.oldStart AND c.GioKetThuc=t.oldEnd AND c.TrangThai=N'Đang áp dụng')=5
        UPDATE c SET GioBatDau=t.newStart, GioKetThuc=t.newEnd FROM CaTruc c JOIN @times t ON c.MaCaTruc=t.id;
END;
GO
EXEC dbo.usp_ApplyEhcDemoDefaults;
GO
