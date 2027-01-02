# Thành viên 3 (Quầy thuốc & Thống kê) — Hoàn thiện Giai đoạn 2 & Giai đoạn 3

Bàn giao được xây dựng trực tiếp từ nhánh **`develop`** của repo nhóm (`https://github.com/pmk0327836248-maker/ehealthcare`) trên nhánh **`feat/pharmacy-tv3`**, bám sát toàn bộ quy ước của TV1, TV2, TV4 và Trưởng nhóm (Spring Boot `4.2.1`, Java 21, Flyway `V1`–`V5`, `V3__stored_procedures.sql`, `layout-staff.html`, `StaffNavigation`, `SecurityConfig`).

---

## 1. Hạng mục đã hoàn thiện (Giai đoạn 2 + Giai đoạn 3 + Sửa lỗi GĐ1)

### A. Sửa lỗi tồn đọng từ Giai đoạn 1
1. **Thẻ bảo hiểm hết hạn (`theHetHan` / demo `THE006`):** Kiểm tra `TrangThai != 'Đang hiệu lực'` hoặc `NgayHetHan < LocalDate.now()` trước khi tính quyền lợi BH → tự động chuyển về gói **`KBH` (0% giảm giá)** thay vì áp mức giảm cũ của thẻ hết hạn.
2. **Đơn `'Tạm dừng xác nhận'` (BR19):** Khóa cứng cả nút thanh toán lẫn nút cấp phát thuốc cho tới khi bác sĩ lập đơn xác nhận lại.
3. **`style-print.css`:** Đổi selector ẩn in từ `header, footer` sang `header:not(.print-header), footer:not(.print-footer)` để an toàn cho biểu mẫu in của TV1/TV2/TV3.
4. **Dọn thừa:** Xóa file giữ chỗ cũ `templates/pharmacy/index.html`.

### B. Giai đoạn 2 — UC14 (Thu ngân) & UC15 (Cấp phát thuốc trừ kho 1 lần)
- **UC14 (`POST /pharmacy/api/thanh-toan` — `@Transactional`):**
  - Tính `TienThuoc`, `TongChiPhi (T)`, áp dụng công thức QĐ1 và quy tắc làm tròn NFR05 bằng `BigDecimal` (trung gian thập phân `movePointLeft(2)` → áp trần `min(rawB, C_max, T)` → làm tròn 1 lần `RoundingMode.HALF_UP` → `ThucThu = T - B`).
  - Khóa bi quan `PhieuKham` chống thanh toán trùng, lưu `HoaDon` trạng thái **`'Đã thanh toán'`** kèm `NgayThanhToan` (khớp mọi `CHECK` trong `V1__init_schema.sql`).
  - Cập nhật `PhieuKham.TrangThaiDon`: có đơn → **`'Chờ phát thuốc'`** (mở khóa M06b theo BR10); không có đơn (Alt 1a) → giữ **`'Không có đơn'`**.
  - Ghi **Audit Log BR20** qua `AuditLogService.logUc14ThanhToan(...)` trong cùng `@Transactional`.
- **UC15 (`POST /pharmacy/api/phat-thuoc` — `@Transactional`):**
  - Kiểm tra cứng **BR10** (bắt buộc `'Đã thanh toán'`), **BR19** (khóa nếu `'Tạm dừng xác nhận'`), **UC15-3a** (kiểm tra đủ tồn kho, báo rõ tên thuốc thiếu).
  - Tự động gọi Stored Procedure **`sp_PhatThuocVaTruKho`** (`V3__stored_procedures.sql`) trên SQL Server (có JPA `PESSIMISTIC_WRITE` + `AuditLogService.logUc15PhatThuoc` fallback khi test độc lập) để **trừ tồn kho nguyên tử đúng 1 lần (BR18)**, chuyển `'Đã phát thuốc'` và ghi Audit Log.

### C. Giai đoạn 3 — Modal M07 (BM5), BR19 (UC15) & M13 Thống kê (UC17)
- **Modal M07 — Xem trước & In Hóa đơn BM5 (`m06-quay-thuoc.html`, `pharmacy-m06.js`, `GET /pharmacy/api/hoa-don/{maPhieuKham}`):**
  - Tự mở sau khi thu tiền UC14, hỗ trợ chọn khổ giấy **A5 (148×210mm)** hoặc **In nhiệt K80 (80mm)** dùng `style-print.css` (`body.printing-modal`).
  - **Nhánh có đơn thuốc:** hiện đầy đủ tiền khám + bảng kê từng thuốc + nút **`Đóng & Mở khóa phát thuốc`** → chuyển sang M06b.
  - **Nhánh không có đơn (Alt 1a):** chỉ hiện tiền khám chuyên khoa + đổi nút thành **`Đóng`**.
  - **In lại hóa đơn BM5** từ M06b hoặc phiếu đã hoàn tất (nút `Đóng`).
- **Báo đơn bất thường BR19 (`POST /pharmacy/api/bao-bat-thuong`):**
  - Modal nhập lý do bắt buộc (kèm 4 gợi ý nhanh), gọi **`sp_BaoDonBatThuong`** (`V3__stored_procedures.sql`) hoặc Transaction + `AuditLogService.logUc15BaoDonBatThuong` → chuyển `'Tạm dừng xác nhận'` và khóa cứng cấp phát (Ex 2b).
- **M13 — Thống kê Doanh thu & Lượt khám (`GET /admin/statistics`, `StatisticsController`, `StatisticsService`, `StatisticsExportService`):**
  - Đăng ký đúng route **`/admin/statistics`** (`ROLE_ADMIN`) nên mục **"Thống kê báo cáo"** trên Sidebar của TV4 (`StaffNavigation.statisticsAvailable()`) tự động bật sáng và kế thừa nguyên vẹn `layout-staff.html` + `staff.css`.
  - Bộ lọc 4 chế độ (**Khoảng thời gian / Ngày / Tháng / Năm**), lọc **Chuyên khoa / Bác sĩ** liên động, **chặn tuyệt đối `tuNgay > denNgay`** ở cả client lẫn server.
  - Cộng trực tiếp các hóa đơn **`'Đã thanh toán'`** (`BR18`), hiển thị đủ **05 thẻ KPI** (`Tổng lượt khám`, `Tiền khám`, `Tiền thuốc`, `BH chi trả`, `Thực thu`), **biểu đồ cột xếp chồng Chart.js offline** (WebJar `org.webjars.npm:chart.js:4.4.7` chạy không cần Internet trên mạng LAN) và **3 bảng đối soát kèm dòng Tổng cộng**.
  - **Xuất Excel (`.xlsx` — Apache POI `poi-ooxml`):** 2 sheet (`Tổng hợp thống kê` + `Chi tiết hóa đơn`), font Arial Unicode chuẩn tiếng Việt.
  - **Xuất PDF (`.pdf` — OpenPDF `2.0.3`):** khổ ngang A4, **nhúng font TrueType Unicode (`BaseFont.IDENTITY_H, BaseFont.EMBEDDED`)** mở trên mọi máy Windows/macOS/Linux không lỗi font tiếng Việt.

---

## 2. Danh sách tệp thay đổi / bổ sung so với nhánh `develop`

Xem nhanh toàn bộ diff so với `develop` bằng lệnh:
```powershell
git diff --stat develop
```

- **Chỉnh sửa nhẹ để tích hợp:**
  - `pom.xml` (thêm 1 WebJar offline: `org.webjars.npm:chart.js:4.4.7`)
  - `repository/HoaDonRepository.java`, `PhieuKhamRepository.java`, `ThuocRepository.java`, `BacSiRepository.java`
  - `static/css/style-print.css`
  - `controller/pharmacy/QuayThuocController.java`, `service/pharmacy/QuayThuocService.java`
  - `templates/pharmacy/m06-quay-thuoc.html`, `static/css/pharmacy-m06.css`, `static/js/pharmacy-m06.js`
  - `test/.../service/pharmacy/QuayThuocServiceTest.java`
- **Tạo mới hoàn toàn (PKG04 M07 + UC17 M13):**
  - `dto/pharmacy/`: `HoaDonBm5Dto.java`, `ThanhToanRequest.java`, `PhatThuocRequest.java`, `BaoDonBatThuongRequest.java`, `KetQuaThaoTacQuayThuocDto.java`
  - `dto/statistics/`: `StatisticsReportDto.java`, `StatisticsGroupRowDto.java`, `StatisticsInvoiceRowDto.java`
  - `service/statistics/`: `StatisticsService.java`, `StatisticsExportService.java`
  - `controller/admin/StatisticsController.java`
  - `templates/admin/statistics.html`, `static/css/statistics-m13.css`, `static/js/statistics-m13.js`
  - `test/.../service/statistics/StatisticsServiceAndExportTest.java`

---

## 3. Hướng dẫn chạy kiểm thử & đẩy PR lên GitHub

> **Lưu ý Windows:** `mvnw.cmd` (Maven Wrapper 3.10.2) có thể gặp lỗi nếu đường dẫn thư mục chứa dấu tiếng Việt (`ĐỒ án CNPM`). Khi chạy lệnh trên máy cá nhân, bạn nên mở bằng IntelliJ/VS Code hoặc để thư mục ở đường dẫn không dấu (VD: `D:\ehealthcare`).

```powershell
# 1. Chạy toàn bộ Unit Tests (không cần SQL Server)
.\mvnw.cmd test -Dtest="AuditLogServiceTest,QuayThuocServiceTest,StatisticsServiceAndExportTest,ShiftUtilsTest,KioskGreetingHelperTest,DutyTimesTest,ValidationRulesTest"

# 2. Chạy ứng dụng (cần tạo src/main/resources/application-local.properties theo file .example)
.\mvnw.cmd spring-boot:run

# 3. Đẩy nhánh feat/pharmacy-tv3 và tạo Pull Request vào develop
git add -A
git commit -m "feat(tv3): hoan thien Giai doan 2 & 3 (UC14 M07/BM5, UC15 BR18/BR19, UC17 M13 Excel/PDF)"
git push -u origin feat/pharmacy-tv3
```
