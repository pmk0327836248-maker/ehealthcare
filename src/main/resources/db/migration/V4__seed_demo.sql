-- TV4: V2 đã có checksum trên main. Dùng chung một nguồn cho Flyway và reset_demo.sql.
CREATE OR ALTER PROCEDURE dbo.usp_SeedEhcDemo
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @today date = CAST(GETDATE() AS date);

    -- Giữ tài khoản đã khởi tạo bởi DataInitializer, kể cả khi đã đổi mật khẩu.
    INSERT INTO TaiKhoanNhanVien (MaNhanVien, TenDangNhap, MatKhauHash, HoTen, VaiTro, TrangThai)
    SELECT * FROM (VALUES
      ('NV001','admin','$2a$10$wG5wU1.a4EZgpK9wZaaRZ.3hc0aqPg6YFGh12Kwci9snqJWkmVOQO',N'Phạm Minh Khoa',N'Nhân viên quản lý',N'Hoạt động'),
      ('NV002','bacsi1','$2a$10$AvoQhcIQop3fjf/CKwtXfuOQ860YKkmU90/OwSygc.66LWQb0ldgy',N'Nguyễn Minh An',N'Bác sĩ',N'Hoạt động'),
      ('NV003','quaythuoc1','$2a$10$/7SMU.zXiOtdvz3jeE.S3eJv6A0NtD9iJDO74zMIS7OgYzBt6i1IO',N'Lê Thị Thu Ngân',N'Nhân viên quầy thuốc & Thu ngân',N'Hoạt động'),
      ('NV004','khoatest','$2a$10$EliXfvF.JOQwlK5YDHwc5OvJjWJoShp7wkk6pLizOYh/MhQtQEfq2',N'Tài khoản kiểm thử',N'Bác sĩ',N'Bị khóa')
    ) AS v(id, loginName, hashValue, fullName, roleName, statusName)
    WHERE NOT EXISTS (SELECT 1 FROM TaiKhoanNhanVien t WHERE t.MaNhanVien=v.id);

    INSERT INTO CaTruc (MaCaTruc,TenCaTruc,GioBatDau,GioKetThuc,ThuTu) VALUES
      ('CA01',N'Ca Sáng','06:00','11:00',1), ('CA02',N'Ca Trưa','11:00','13:00',2),
      ('CA03',N'Ca Chiều','13:00','17:00',3), ('CA04',N'Ca Tối','17:00','22:00',4),
      ('CA05',N'Ca Khuya','22:00','06:00',5);

    INSERT INTO LoaiBaoHiem (MaLoaiBH,TenLoaiBH,PhiHangThang,TyLeChiTra,MucToiDa) VALUES
      ('BH1',N'Loại 1',150000,80,500000), ('BH2',N'Loại 2',80000,50,250000),
      ('KBH',N'Không bảo hiểm',0,0,0);

    INSERT INTO ChuyenKhoa (MaChuyenKhoa,TenChuyenKhoa,DonGiaKham) VALUES
      ('NOI',N'Nội tổng quát',120000), ('NHI',N'Nhi khoa',100000),
      ('TMH',N'Tai Mũi Họng',150000), ('MAT',N'Mắt',130000);

    INSERT INTO Thuoc (MaThuoc,TenThuoc,DonViTinh,DonGia,SoLuongTon) VALUES
      ('T001',N'Paracetamol 500 mg',N'Viên',1501,200), ('T002',N'Vitamin C 500 mg',N'Viên',1000,20),
      ('T003',N'Oresol',N'Gói',3500,1), ('T004',N'Natri clorid 0,9%',N'Chai',6500,0),
      ('T005',N'Loratadin 10 mg',N'Viên',2000,21), ('T006',N'Kẽm 10 mg',N'Viên',1200,85);

    INSERT INTO BacSi (MaBacSi,MaNhanVien,HoTen,TrinhDo,MaChuyenKhoa,PhongMacDinh,SoDienThoai)
    SELECT 'BS001',MaNhanVien,HoTen,N'Chuyên khoa I','NOI','P101','0900000101'
    FROM TaiKhoanNhanVien WHERE MaNhanVien='NV002';
    INSERT INTO BacSi (MaBacSi,HoTen,TrinhDo,MaChuyenKhoa,PhongMacDinh,SoDienThoai) VALUES
      ('BS002',N'Trần Hà My',N'Thạc sĩ','NHI','P102','0900000102'),
      ('BS003',N'Lê Quang Huy',N'Chuyên khoa II','TMH','P103','0900000103');

    INSERT INTO BenhNhan (MaBenhNhan,HoTen,NgaySinh,GioiTinh,DiaChi,SDTBenhNhan,SDTNguoiNha,NhomMau,YeuToRh) VALUES
      ('BN001',N'Đỗ Minh Khôi',DATEADD(year,-10,@today),N'Nam',N'Hà Nội','0900000001','0900000011','A','Rh+'),
      ('BN002',N'Vũ Ngọc Mai',DATEADD(day,1,DATEADD(year,-15,@today)),N'Nữ',N'Hà Nội','0900000002','0900000012','AB','Rh-'),
      ('BN003',N'Trần Hoàng Nam',DATEADD(year,-15,@today),N'Nam',N'Hải Phòng','0900000003','0900000013','B','Rh+'),
      ('BN004',N'Ngô Thu Hà',DATEADD(day,1,DATEADD(year,-60,@today)),N'Nữ',N'Huế','0900000004','0900000014','O','Rh+'),
      ('BN005',N'Phan Văn Bình',DATEADD(year,-60,@today),N'Nam',N'Đà Nẵng','0900000005','0900000015','A','Rh-'),
      ('BN006',N'Lý Kim Lan',DATEADD(year,-68,@today),N'Nữ',N'Hà Nội','0900000006','0900000016','B','Rh+');

    INSERT INTO TheBaoHiem (MaTheTu,MaBenhNhan,MaLoaiBH,NgayCap,NgayHetHan,TrangThai)
    SELECT v.cardNo,v.bn,v.planCode,DATEADD(year,-1,@today),DATEADD(day,v.daysLeft,@today),
           CASE WHEN v.daysLeft<0 THEN N'Hết hiệu lực' ELSE N'Đang hiệu lực' END
    FROM (VALUES ('THE001','BN001','BH1',365),('THE002','BN002','BH2',365),
                 ('THE003','BN003','KBH',365),('THE004','BN004','BH1',365),
                 ('THE005','BN005','BH2',365),('THE006','BN006','BH1',-1)) v(cardNo,bn,planCode,daysLeft);

    INSERT INTO HoSoSucKhoe (MaBenhNhan,NamCapNhat,NgayDo,ChieuCao,CanNang,NhipTim,MaNhanVien)
    SELECT MaBenhNhan,YEAR(@today),@today,IIF(MaBenhNhan='BN001',138,165),
           IIF(MaBenhNhan='BN001',32,58),76,'NV001' FROM BenhNhan;

    -- Một bác sĩ có tài khoản demo ở mọi ca, kể cả sau 00:00.
    INSERT INTO LichTruc (NgayTruc,MaCaTruc,MaBacSi,MaPhongKham)
    SELECT DATEADD(day,d.offsetDay,@today),c.MaCaTruc,'BS001','P101'
    FROM CaTruc c CROSS JOIN (VALUES (-1),(0),(1)) d(offsetDay)
    WHERE d.offsetDay >= 0 OR c.MaCaTruc='CA05';
END;
GO

-- Chỉ tự nạp vào DB rỗng hoặc bản khung chỉ có tài khoản mẫu. Không trộn dữ liệu thật.
IF NOT EXISTS (SELECT 1 FROM CaTruc) AND NOT EXISTS (SELECT 1 FROM LoaiBaoHiem)
   AND NOT EXISTS (SELECT 1 FROM ChuyenKhoa) AND NOT EXISTS (SELECT 1 FROM Thuoc)
   AND NOT EXISTS (SELECT 1 FROM BenhNhan) AND NOT EXISTS (SELECT 1 FROM NhatKyHeThong)
   AND NOT EXISTS (
     SELECT 1 FROM TaiKhoanNhanVien
     WHERE NOT ((MaNhanVien='NV001' AND TenDangNhap='admin' AND VaiTro=N'Nhân viên quản lý')
             OR (MaNhanVien='NV002' AND TenDangNhap='bacsi1' AND VaiTro=N'Bác sĩ')
             OR (MaNhanVien='NV003' AND TenDangNhap='quaythuoc1' AND VaiTro=N'Nhân viên quầy thuốc & Thu ngân')
             OR (MaNhanVien='NV004' AND TenDangNhap='khoatest' AND TrangThai=N'Bị khóa'))
   )
BEGIN
    EXEC dbo.usp_SeedEhcDemo;
    EXEC sys.sp_addextendedproperty @name=N'EHC_Demo', @value=1;
END;
GO
