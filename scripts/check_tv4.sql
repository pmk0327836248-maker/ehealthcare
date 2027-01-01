-- Chỉ đọc. Chạy trong SSMS trên DB demo. Không cần biết các mã IDENTITY sau reset.
SET NOCOUNT ON;
DECLARE @day date = CAST(GETDATE() AS date);

-- M10, M12. Đối chiếu cả các phiên bản cũ của ca đã đổi giờ.
SELECT c.MaCaTruc,c.TenCaTruc,c.GioBatDau,c.GioKetThuc,c.TrangThai,
       COUNT(l.MaLichTruc) AS SoLich
FROM CaTruc c LEFT JOIN LichTruc l ON c.MaCaTruc=l.MaCaTruc
GROUP BY c.MaCaTruc,c.TenCaTruc,c.GioBatDau,c.GioKetThuc,c.TrangThai
ORDER BY c.GioBatDau,c.MaCaTruc;

-- 0 dòng nếu không trùng giờ, kể cả ranh giới nửa đêm.
WITH Ca AS (
    SELECT MaCaTruc,GioBatDau,GioKetThuc,
           LEAD(GioBatDau) OVER (ORDER BY GioBatDau,MaCaTruc) AS Tiep,
           MIN(GioBatDau) OVER () AS DauNgay
    FROM CaTruc WHERE TrangThai=N'Đang áp dụng'
)
SELECT * FROM Ca WHERE GioBatDau=GioKetThuc
    OR (Tiep IS NOT NULL AND (GioKetThuc<GioBatDau OR GioKetThuc>Tiep))
    OR (Tiep IS NULL AND GioKetThuc<GioBatDau AND GioKetThuc>DauNgay);

-- Dữ liệu đối chiếu cho A09, B03, C27, C48. Dùng tham số hiện hành sau reset.
WITH Mau AS (
    SELECT * FROM (VALUES ('A09','BH1',121501,60751),('B03','KBH',120000,0),
              ('C27a','BH1',2000000,500000),('C27b','BH2',1000000,800000),
              ('C27c','BH2',1500000,1000000)) v(MaThu,MaLoaiBH,Tong,KyVong)
)
SELECT m.MaThu,m.MaLoaiBH,b.PhiHangThang,b.TyLeChiTra,b.MucToiDa,m.Tong,
       q.BHTra,m.Tong-q.BHTra AS ThucThu,
       CASE WHEN q.BHTra=m.KyVong THEN N'Khớp' ELSE N'Kiểm tra cấu hình' END AS KetQua
FROM Mau m LEFT JOIN LoaiBaoHiem b ON b.MaLoaiBH=m.MaLoaiBH
CROSS APPLY (SELECT ROUND(LEAST(m.Tong, m.Tong*b.TyLeChiTra/100, b.MucToiDa),0) AS BHTra) q
ORDER BY m.MaThu;

-- NFR05. Phải dùng tỷ lệ, trần đã chụp trên từng hóa đơn. Nếu khớp sẽ trả 0 dòng.
SELECT MaHoaDon, TongChiPhi, TienBHChiTra, q.BHTra AS KyVong, TienBNThucThu
FROM HoaDon
CROSS APPLY (SELECT ROUND(LEAST(TongChiPhi, TongChiPhi*TyLeChiTraApDung/100, MucToiDaApDung),0) AS BHTra) q
WHERE TrangThai=N'Đã thanh toán'
  AND (TienBHChiTra<>q.BHTra OR TienBNThucThu<>TongChiPhi-q.BHTra);

-- Đối chiếu 5 chỉ số sau A và B trên DB trống đầu ngày. Chỉ tính hóa đơn đã thu.
SELECT COUNT(*) AS LuotDaThu, SUM(TienKham) AS Kham, SUM(TienThuoc) AS Thuoc,
       SUM(TienBHChiTra) AS BaoHiem, SUM(TienBNThucThu) AS ThucThu
FROM HoaDon WHERE TrangThai=N'Đã thanh toán'
AND NgayThanhToan>=@day AND NgayThanhToan<DATEADD(day,1,@day);

-- BR20. Giá trị cũ có thể NULL khi tạo mới. Không in dữ liệu bệnh án.
SELECT TOP (20) MaLog,ThoiDiem,MaNhanVien,HanhDong,DoiTuong,MaDoiTuong,GiaTriCu,GiaTriMoi,
       CASE WHEN (GiaTriCu IS NULL OR ISJSON(GiaTriCu)=1) AND ISJSON(GiaTriMoi)=1
            THEN N'Hợp lệ' ELSE N'Kiểm tra lại' END AS DinhDangJSON
FROM NhatKyHeThong WHERE DoiTuong IN ('ChuyenKhoa','Thuoc','CaTruc','LoaiBaoHiem')
ORDER BY MaLog DESC;
