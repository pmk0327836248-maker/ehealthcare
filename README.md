# Hệ thống Quản lý Khám bệnh & Phát thuốc — eHealthCare
Đồ án Công nghệ Phần mềm xây dựng hệ thống quản lý khám chữa bệnh, đăng ký Kiosk tự phục vụ, kê đơn, thu ngân bảo hiểm và cấp phát thuốc nội bộ cho bệnh viện.

## 1. Kiến trúc & Công nghệ sử dụng

* **Ngôn ngữ & Framework:** Java 21 (JDK 21+), Spring Boot, Spring MVC, Spring Data JPA (Hibernate)

* **Giao diện:** Thymeleaf, Thymeleaf Layout Dialect, HTML5 / CSS3

* **Bảo mật:** Spring Security, mã hóa mật khẩu `BCryptPasswordEncoder`

* **Cơ sở dữ liệu:** Microsoft SQL Server (Mixed Mode Authentication, TCP/IP cổng `1433`)

* **Quản lý phiên bản CSDL:** Flyway Migration (`V1`–`V3`)

* **Công cụ hỗ trợ:** Maven (Maven Wrapper), Lombok, IntelliJ IDEA / VS Code / Eclipse

## 2. Thành quả hiện tại (Giai đoạn Khung lõi & Xác thực)

### 2.1. Cơ sở dữ liệu & Flyway Migration

* **`V1__init_schema.sql`:** Khởi tạo đủ **15 bảng chuẩn hóa** kèm toàn bộ khóa chính, khóa ngoại và ràng buộc `CHECK` nghiệp vụ (`CaTruc`, `LoaiBaoHiem`, `ChuyenKhoa`, `TaiKhoanNhanVien`, `Thuoc`, `BenhNhan`, `TheBaoHiem`, `BacSi`, `HoSoSucKhoe`, `NhatKyHeThong`, `LichTruc`, `LuotDangKy`, `PhieuKham`, `ChiTietDonThuoc`, `HoaDon`).

* **`V2__seed_data.sql`:** Script nạp dữ liệu khởi tạo ban đầu.

* **`V3__stored_procedures.sql`:** Cài đặt 3 Stored Procedures lõi:

  * `sp_CapSoThuTu` (cấp số thứ tự theo ca trực & bác sĩ)

  * `sp_PhatThuocVaTruKho` (giao dịch nguyên tử trừ tồn kho & ghi nhận phát thuốc)

  * `sp_BaoDonBatThuong` (tạm dừng xác nhận đơn thuốc bất thường)

### 2.2. Tầng Lõi Java (Core Layer)

* **`AppConstants.java`:** Khóa cứng toàn bộ hằng số vai trò, trạng thái và loại hành động Audit Log khớp 100% ràng buộc `CHECK` của SQL Server.

* **15 lớp `@Entity` & 15 `JpaRepository`:** Cấu hình `PhysicalNamingStrategyStandardImpl` giữ nguyên tên bảng/cột PascalCase, đã vượt qua kiểm chứng `spring.jpa.hibernate.ddl-auto=validate`.

### 2.3. Đăng nhập, Phân quyền (`UC16` – `M08`) & Master Layout

* **Phân quyền 4 phân hệ:**

  * `/kiosk/**` (`PKG02`): Mở tự do cho bệnh nhân thao tác tại Kiosk không cần đăng nhập.

  * `/admin/**` (`PKG01`): Chỉ dành cho **Nhân viên quản lý** (`ROLE_ADMIN`).

  * `/clinic/**` (`PKG03`): Chỉ dành cho **Bác sĩ** (`ROLE_DOCTOR`).

  * `/pharmacy/**` (`PKG04`): Chỉ dành cho **Nhân viên quầy thuốc & Thu ngân** (`ROLE_PHARMACY`).

* **Bảo mật:** Mã hóa BCrypt, tự động chặn tài khoản có trạng thái `'Bị khóa'`, trang báo lỗi `403` khi truy cập trái vai trò, đăng xuất hủy phiên an toàn về `M08`.

* **Giao diện dùng chung:** Hoàn thiện màn hình đăng nhập `M08` (`templates/auth/login.html`), khung **Master Layout** (`templates/layout/base.html`) gồm Header cố định và Sidebar 200px cho `PKG01`, sẵn sàng để các phân hệ con kế thừa.

## 3. Cấu trúc thư mục chính

```
src/main/
├── java/com/ehealthcare/ehealthcare/
│   ├── common/          # AppConstants (hằng số hệ thống)
│   ├── config/          # SecurityConfig, CustomUserDetails, DataInitializer, GlobalModelAttributes
│   ├── controller/auth/ # AuthController (M08 & điều hướng 3 vai trò)
│   ├── entity/          # 15 lớp JPA @Entity ánh xạ 1-1 với SQL Server
│   ├── repository/      # 15 interface JpaRepository
│   └── service/auth/    # CustomUserDetailsService
└── resources/
    ├── db/migration/    # V1__init_schema.sql, V2__seed_data.sql, V3__stored_procedures.sql
    ├── static/css/      # style.css (UI Style Guide dùng chung)
    ├── templates/       # layout/base.html, auth/login.html, auth/access-denied.html & khung đích
    ├── application.properties
    └── application-local.properties.example


```

## 4. Hướng dẫn cài đặt & chạy dự án (Dành cho thành viên nhóm)

### Bước 1: Yêu cầu môi trường

* **JDK 21 trở lên** (đã cấu hình biến môi trường `JAVA_HOME`).

* **IDE tùy chọn:** IntelliJ IDEA, **Visual Studio Code** (cài thêm *Extension Pack for Java* và *Spring Boot Extension Pack*), hoặc **Eclipse / Spring Tool Suite (STS)** — hoặc chạy trực tiếp bằng dòng lệnh không cần IDE.

* Microsoft SQL Server đã bật **Mixed Mode Authentication** và bật **TCP/IP cổng `1433`** trong SQL Server Configuration Manager.

### Bước 2: Tạo cơ sở dữ liệu rỗng

Mở SSMS và chạy lệnh:

```
CREATE DATABASE eHealthCareDB;

```

### Bước 3: Cấu hình kết nối cá nhân

1. Vào thư mục `src/main/resources/`.

2. Copy file `application-local.properties.example` và đổi tên bản sao thành **`application-local.properties`**.

3. Điền đúng `username` và `password` SQL Server trên máy bạn *(file này đã nằm trong `.gitignore` nên không bị đẩy lên GitHub)*.

### Bước 4: Khởi chạy ứng dụng

Bạn có thể chạy dự án bằng **1 trong 3 cách** sau:

* **Cách 1 — Chạy bằng dòng lệnh (Terminal / PowerShell — không phụ thuộc IDE):**
  Mở Terminal tại thư mục gốc dự án và chạy Maven Wrapper có sẵn:

  ```
  # Trên Windows (PowerShell / CMD)
  .\mvnw.cmd spring-boot:run
  
  # Trên macOS / Linux
  ./mvnw spring-boot:run
  
  ```

* **Cách 2 — Chạy bằng IntelliJ IDEA:**
  Mở dự án $\rightarrow$ đợi Maven đồng bộ xong $\rightarrow$ mở `EhealthcareApplication.java` và bấm **Run**.

* **Cách 3 — Chạy bằng VS Code hoặc Eclipse / STS:**

  * **VS Code:** Mở thư mục dự án $\rightarrow$ mở `EhealthcareApplication.java` $\rightarrow$ bấm nút **Run** phía trên hàm `main` (hoặc chạy qua tab *Spring Boot Dashboard*).

  * **Eclipse / STS:** *Import Existing Maven Project* $\rightarrow$ chuột phải vào `EhealthcareApplication.java` $\rightarrow$ chọn **Run As** $\rightarrow$ **Java Application** (hoặc **Spring Boot App**).

Sau khi khởi chạy thành công, Flyway sẽ tự động tạo đủ 15 bảng, 3 Stored Procedures và `DataInitializer` sẽ tự nạp 4 tài khoản kiểm thử. Truy cập trình duyệt tại: **`http://localhost:8080/login`**

## 5. Tài khoản kiểm thử mặc định (`M08`)

Mật khẩu chung cho toàn bộ tài khoản mẫu là **`123456`** (đã mã hóa BCrypt trong CSDL):

| Tên đăng nhập | Vai trò | Trạng thái | Đường dẫn sau đăng nhập | 
| ----- | ----- | ----- | ----- | 
| `admin` | Nhân viên quản lý (`PKG01`) | Hoạt động | `/admin/patients` | 
| `bacsi1` | Bác sĩ (`PKG03`) | Hoạt động | `/clinic` | 
| `quaythuoc1` | Nhân viên quầy thuốc & Thu ngân (`PKG04`) | Hoạt động | `/pharmacy` | 
| `khoatest` | Bác sĩ | **Bị khóa** | Chặn đăng nhập (báo lỗi khóa) | 

## 6. Quy ước làm việc nhóm & Nhánh Git

* **Không code trực tiếp trên nhánh `main`**, mỗi thành viên làm việc trên nhánh riêng được phân công:

  * `feat/auth-security`: Khung lõi, Bảo mật `UC16` & Master Layout

  * `feat/kiosk-tv1`: Phân hệ Kiosk tự phục vụ (`PKG02`: `M01`–`M04`, `UC06`–`UC08`)

  * `feat/clinic-tv2`: Phân hệ Phòng khám Bác sĩ (`PKG03`: `M05a`–`M05b`, `UC09`–`UC12`)

  * `feat/pharmacy-tv3`: Phân hệ Quầy thuốc & Thu ngân (`PKG04`: `M06a`–`M07`, `UC13`–`UC15`)

  * `feat/admin-tv4`: Phân hệ Quản trị & Hồ sơ sức khỏe (`PKG01`: `M09a`–`M13`, `UC01`–`UC05`, `UC17`)

* **Quy tắc Flyway:** Tuyệt đối **không sửa lại** nội dung các file `V1`, `V2`, `V3` sau khi đã gộp vào `main`. Mọi thay đổi CSDL về sau phải tạo file mới dạng `V4__mo_ta.sql`.