package com.ehealthcare.ehealthcare.service.pharmacy;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiPhiTamTinhDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiTietThuocViewDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.HoaDonBm5Dto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaThaoTacQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaTraCuuDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamLookupItemDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto.TrangThaiManHinh;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import com.ehealthcare.ehealthcare.repository.ChiTietDonThuocRepository;
import com.ehealthcare.ehealthcare.repository.HoaDonRepository;
import com.ehealthcare.ehealthcare.repository.LoaiBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.PhieuKhamRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.repository.TheBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.ThuocRepository;
import com.ehealthcare.ehealthcare.service.AuditLogService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ Phân hệ Quầy phát thuốc &amp; Thu ngân (PKG04: UC13, UC14, UC15, M06a/b, M07 - BM5).
 *
 * <ul>
 *     <li><b>UC13</b>: Tra cứu đa tiêu chí (Mã phiếu / Mã thẻ BH / Họ tên / SĐT), mở thẳng M06b nếu đã TT chưa phát (Alt 3a).</li>
 *     <li><b>UC14 (M06a / M07)</b>: Tính phí QĐ1 + làm tròn NFR05 bằng {@code BigDecimal}, lưu {@code HoaDon}
 *         trạng thái {@code Đã thanh toán} kèm {@code NgayThanhToan}, chuyển {@code PhieuKham} sang {@code Chờ phát thuốc}
 *         (hoặc giữ {@code Không có đơn} theo Alt 1a), ghi Audit Log BR20 và trả dữ liệu in BM5.</li>
 *     <li><b>UC15 (M06b)</b>: Mở khóa phát thuốc sau thanh toán (BR10), gọi Stored Procedure {@code sp_PhatThuocVaTruKho}
 *         (hoặc JPA PESSIMISTIC_WRITE fallback) kiểm tra tồn kho (UC15-3a), trừ kho nguyên tử đúng 1 lần (BR18),
 *         cập nhật {@code Đã phát thuốc} &amp; ghi Audit Log BR20.</li>
 *     <li><b>UC15 (BR19)</b>: Báo đơn thuốc bất thường, gọi {@code sp_BaoDonBatThuong} / Transaction chuyển
 *         {@code Tạm dừng xác nhận}, lưu {@code LyDoBatThuong} &amp; ghi Audit Log BR20; khóa cứng phát thuốc (Ex 2b).</li>
 * </ul>
 */
@Service
public class QuayThuocService {

    private static final int MAX_SEARCH_RESULTS = 30;
    private static final int MAX_PENDING_SHORTCUTS = 8;
    private static final DateTimeFormatter HD_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PhieuKhamRepository phieuKhamRepository;
    private final ChiTietDonThuocRepository chiTietDonThuocRepository;
    private final HoaDonRepository hoaDonRepository;
    private final TheBaoHiemRepository theBaoHiemRepository;
    private final LoaiBaoHiemRepository loaiBaoHiemRepository;
    private final ThuocRepository thuocRepository;
    private final TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;
    private final AuditLogService auditLogService;
    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    @PersistenceContext
    private EntityManager entityManager;

    @Value("${ehealthcare.pharmacy.use-stored-proc:auto}")
    private String useStoredProcMode = "auto";

    @Autowired
    public QuayThuocService(
            PhieuKhamRepository phieuKhamRepository,
            ChiTietDonThuocRepository chiTietDonThuocRepository,
            HoaDonRepository hoaDonRepository,
            TheBaoHiemRepository theBaoHiemRepository,
            LoaiBaoHiemRepository loaiBaoHiemRepository,
            ThuocRepository thuocRepository,
            TaiKhoanNhanVienRepository taiKhoanNhanVienRepository,
            AuditLogService auditLogService,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
            ObjectProvider<DataSource> dataSourceProvider) {
        this.phieuKhamRepository = phieuKhamRepository;
        this.chiTietDonThuocRepository = chiTietDonThuocRepository;
        this.hoaDonRepository = hoaDonRepository;
        this.theBaoHiemRepository = theBaoHiemRepository;
        this.loaiBaoHiemRepository = loaiBaoHiemRepository;
        this.thuocRepository = thuocRepository;
        this.taiKhoanNhanVienRepository = taiKhoanNhanVienRepository;
        this.auditLogService = auditLogService;
        this.jdbcTemplate = jdbcTemplateProvider != null ? jdbcTemplateProvider.getIfAvailable() : null;
        this.dataSource = dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
    }

    /** Constructor thuận tiện cho Unit Test không cần JDBC/DataSource. */
    public QuayThuocService(
            PhieuKhamRepository phieuKhamRepository,
            ChiTietDonThuocRepository chiTietDonThuocRepository,
            HoaDonRepository hoaDonRepository,
            TheBaoHiemRepository theBaoHiemRepository,
            LoaiBaoHiemRepository loaiBaoHiemRepository,
            ThuocRepository thuocRepository,
            TaiKhoanNhanVienRepository taiKhoanNhanVienRepository,
            AuditLogService auditLogService) {
        this(phieuKhamRepository, chiTietDonThuocRepository, hoaDonRepository, theBaoHiemRepository,
                loaiBaoHiemRepository, thuocRepository, taiKhoanNhanVienRepository, auditLogService, null, null);
        this.useStoredProcMode = "false";
    }

    // =========================================================================
    // 1. UC13: TRA CỨU PHIẾU KHÁM BỆNH (M06a / M06b)
    // =========================================================================

    @Transactional(readOnly = true)
    public KetQuaTraCuuDto traCuuPhieuKham(String tuKhoaRaw, String maPhieuKhamChon) {
        KetQuaTraCuuDto ketQua = new KetQuaTraCuuDto();
        String tuKhoa = (tuKhoaRaw == null) ? "" : tuKhoaRaw.trim();
        String maChon = (maPhieuKhamChon == null) ? "" : maPhieuKhamChon.trim();
        ketQua.setTuKhoa(tuKhoa);

        if (tuKhoa.isEmpty() && !maChon.isEmpty()) {
            ketQua.setDaTimKiem(true);
            Optional<PhieuKham> exact = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maChon);
            if (exact.isEmpty()) {
                ketQua.setTimThay(false);
                ketQua.setThongBaoLoi("Không tìm thấy phiếu khám có mã \"" + maChon + "\" (UC13-2a).");
                return ketQua;
            }
            PhieuKham pk = exact.get();
            ketQua.setTuKhoa(pk.getMaPhieuKham());
            ketQua.setTimThay(true);
            ketQua.setDanhSachKetQua(buildLookupSummaryList(List.of(pk)));
            ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(pk));
            return ketQua;
        }

        if (tuKhoa.isEmpty()) {
            ketQua.setDaTimKiem(false);
            ketQua.setTimThay(false);
            return ketQua;
        }

        ketQua.setDaTimKiem(true);

        Optional<PhieuKham> exactByCode = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(tuKhoa);
        if (exactByCode.isPresent() && maChon.isEmpty()) {
            PhieuKham pk = exactByCode.get();
            ketQua.setTimThay(true);
            ketQua.setDanhSachKetQua(buildLookupSummaryList(List.of(pk)));
            ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(pk));
            return ketQua;
        }

        List<PhieuKham> matches = phieuKhamRepository.searchForPharmacy(tuKhoa, PageRequest.of(0, MAX_SEARCH_RESULTS));
        if (matches.isEmpty()) {
            ketQua.setTimThay(false);
            ketQua.setThongBaoLoi("Không tìm thấy phiếu khám nào phù hợp với từ khóa \"" + tuKhoa
                    + "\". Vui lòng kiểm tra lại Mã phiếu, Mã thẻ BH, Họ tên hoặc SĐT (UC13-2a).");
            return ketQua;
        }

        ketQua.setTimThay(true);
        List<PhieuKhamLookupItemDto> summaries = buildLookupSummaryList(matches);
        ketQua.setDanhSachKetQua(summaries);

        PhieuKham selected = selectTargetPhieuKham(matches, summaries, maChon);
        ketQua.setPhieuKhamDangChon(buildChiTietPhieuKham(selected));
        return ketQua;
    }

    @Transactional(readOnly = true)
    public List<PhieuKhamLookupItemDto> layDanhSachChoXuLyGanNhat() {
        List<String> activeStates = List.of(
                AppConstants.TrangThaiDon.CHO_THANH_TOAN,
                AppConstants.TrangThaiDon.CHO_PHAT_THUOC,
                AppConstants.TrangThaiDon.KHONG_CO_DON,
                AppConstants.TrangThaiDon.TAM_DUNG_XAC_NHAN
        );
        List<PhieuKham> recent = phieuKhamRepository.findRecentByTrangThaiDonIn(
                activeStates, PageRequest.of(0, MAX_PENDING_SHORTCUTS));

        List<PhieuKhamLookupItemDto> items = buildLookupSummaryList(recent);
        return items.stream()
                .filter(i -> !(i.isDaThanhToan() && AppConstants.TrangThaiDon.KHONG_CO_DON.equals(i.getTrangThaiDon())))
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 2. UC14 (GĐ2 & M07 GĐ3): XÁC NHẬN THANH TOÁN, LƯU HÓA ĐƠN & IN BM5
    // =========================================================================

    /**
     * UC14: Xác nhận thanh toán viện phí (QĐ1 + NFR05), lưu {@code HoaDon} trạng thái {@code Đã thanh toán}
     * kèm {@code NgayThanhToan}, chuyển {@code PhieuKham} sang {@code Chờ phát thuốc} (nếu có đơn)
     * hoặc giữ {@code Không có đơn} (Alt 1a), và ghi Audit Log BR20 trong cùng 1 Transaction.
     */
    @Transactional
    public KetQuaThaoTacQuayThuocDto xacNhanThanhToan(String maPhieuKhamRaw, String maNhanVien) {
        String maPhieuKham = requireCode(maPhieuKhamRaw, "Vui lòng chọn phiếu khám cần thanh toán.");
        requireCode(maNhanVien, "Không xác định được tài khoản thu ngân đang đăng nhập.");

        // Khóa bi quan dòng PhieuKham để chặn 2 thu ngân bấm thanh toán đồng thời
        phieuKhamRepository.findByIdForUpdate(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\" (UC13-2a)."));

        PhieuKham pk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\" (UC13-2a)."));

        if (AppConstants.DON_TAM_DUNG_XAC_NHAN.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("BR19_SUSPENDED",
                    "Đơn thuốc đang ở trạng thái 'Tạm dừng xác nhận' (BR19). Vui lòng chờ bác sĩ xác nhận lại trước khi thu tiền.");
        }

        Optional<HoaDon> existingHdOpt = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham());
        if (existingHdOpt.isPresent() && AppConstants.HD_DA_THANH_TOAN.equals(existingHdOpt.get().getTrangThai())) {
            throw new BusinessException("ALREADY_PAID",
                    "Phiếu khám \"" + pk.getMaPhieuKham() + "\" đã được thanh toán trước đó (HĐ: "
                            + existingHdOpt.get().getMaHoaDon() + ").");
        }

        // Nạp đơn thuốc & kiểm tra đầy đủ đơn giá (UC14-1b)
        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        boolean coDonThuoc = !AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rawItems.isEmpty();

        BigDecimal tienKham = pk.getDonGiaKhamTaiThoiDiem();
        boolean thieuDonGiaKham = (tienKham == null || tienKham.compareTo(BigDecimal.ZERO) < 0);

        BigDecimal tongTienThuoc = BigDecimal.ZERO;
        boolean thieuDonGiaThuoc = false;
        if (coDonThuoc) {
            for (ChiTietDonThuoc ct : rawItems) {
                BigDecimal dg = ct.getDonGiaTaiThoiDiem();
                Integer sl = ct.getTongSoLuong();
                if (dg == null || dg.compareTo(BigDecimal.ZERO) < 0 || sl == null || sl <= 0) {
                    thieuDonGiaThuoc = true;
                } else {
                    tongTienThuoc = tongTienThuoc.add(dg.multiply(BigDecimal.valueOf(sl)));
                }
            }
        }

        if (thieuDonGiaKham || thieuDonGiaThuoc) {
            String msg = thieuDonGiaKham && thieuDonGiaThuoc
                    ? "Thiếu đơn giá khám chuyên khoa và đơn giá thuốc — không thể xuất hóa đơn (UC14-1b)."
                    : (thieuDonGiaKham
                    ? "Thiếu dữ liệu đơn giá khám chuyên khoa — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b)."
                    : "Thiếu dữ liệu đơn giá của một số thuốc trong đơn — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b).");
            throw new BusinessException("UC14_MISSING_PRICE", msg);
        }

        // Xác định quyền lợi BH hợp lệ (thẻ hết hạn hoặc không thẻ -> bắt buộc về KBH 0%)
        CardResolution cardRes = resolveCardForPatient(pk.getBenhNhan().getMaBenhNhan());
        LoaiBaoHiem loaiBH = cardRes.effectivePlan();
        if (loaiBH == null) {
            throw new BusinessException("INSURANCE_CONFIG_MISSING",
                    "Thiếu cấu hình gói bảo hiểm mặc định KBH trong CSDL.");
        }

        ChiPhiTamTinhDto chiPhi = tinhChiPhiTamTinh(
                tienKham,
                coDonThuoc ? tongTienThuoc : BigDecimal.ZERO,
                loaiBH,
                false,
                false
        );

        LocalDateTime now = LocalDateTime.now();
        TaiKhoanNhanVien thuNgan = taiKhoanNhanVienRepository.getReferenceById(maNhanVien);

        HoaDon hoaDon;
        if (existingHdOpt.isPresent()) {
            // Cập nhật hóa đơn nháp 'Chưa thanh toán' nếu có sẵn
            hoaDon = existingHdOpt.get();
        } else {
            hoaDon = new HoaDon();
            hoaDon.setMaHoaDon(generateMaHoaDon(now));
            hoaDon.setPhieuKham(pk);
        }

        hoaDon.setNhanVienThuNgan(thuNgan);
        hoaDon.setNgayThanhToan(now);
        hoaDon.setTienKham(chiPhi.getTienKham());
        hoaDon.setTienThuoc(chiPhi.getTienThuoc());
        hoaDon.setTongChiPhi(chiPhi.getTongChiPhi());
        hoaDon.setLoaiBaoHiem(loaiBH);
        hoaDon.setTyLeChiTraApDung(chiPhi.getTyLeChiTra());
        hoaDon.setMucToiDaApDung(chiPhi.getMucToiDa());
        hoaDon.setTienBHChiTra(chiPhi.getTienBHChiTra());
        hoaDon.setTienBNThucThu(chiPhi.getTienBNThucThu());
        hoaDon.setTrangThai(AppConstants.HD_DA_THANH_TOAN);

        HoaDon savedHd = hoaDonRepository.save(hoaDon);

        // Cập nhật trạng thái đơn trên PhieuKham (BR10 & UC14 Alt 1a)
        String oldTrangThaiDon = pk.getTrangThaiDon();
        String newTrangThaiDon = coDonThuoc ? AppConstants.DON_CHO_PHAT_THUOC : AppConstants.DON_KHONG_CO_DON;
        pk.setTrangThaiDon(newTrangThaiDon);
        phieuKhamRepository.save(pk);

        // BR20: Ghi Audit Log thanh toán trong cùng Transaction
        Map<String, Object> auditMoi = new LinkedHashMap<>();
        auditMoi.put("maHoaDon", savedHd.getMaHoaDon());
        auditMoi.put("maPhieuKham", pk.getMaPhieuKham());
        auditMoi.put("maLoaiBH", loaiBH.getMaLoaiBH());
        auditMoi.put("tyLeChiTraApDung", savedHd.getTyLeChiTraApDung());
        auditMoi.put("mucToiDaApDung", savedHd.getMucToiDaApDung());
        auditMoi.put("tienKham", savedHd.getTienKham());
        auditMoi.put("tienThuoc", savedHd.getTienThuoc());
        auditMoi.put("tongChiPhi", savedHd.getTongChiPhi());
        auditMoi.put("tienBHChiTra", savedHd.getTienBHChiTra());
        auditMoi.put("tienBNThucThu", savedHd.getTienBNThucThu());
        auditMoi.put("trangThaiHoaDon", savedHd.getTrangThai());
        auditMoi.put("trangThaiDonTruoc", oldTrangThaiDon);
        auditMoi.put("trangThaiDonSau", newTrangThaiDon);
        auditMoi.put("ngayThanhToan", now);

        auditLogService.logUc14ThanhToan(
                maNhanVien,
                savedHd.getMaHoaDon(),
                null,
                auditMoi,
                coDonThuoc
                        ? "Thu tiền & mở khóa cấp phát thuốc cho phiếu " + pk.getMaPhieuKham()
                        : "Thu tiền khám (không kê đơn thuốc - Alt 1a) cho phiếu " + pk.getMaPhieuKham()
        );

        String tenThuNgan = resolveEmployeeName(maNhanVien, thuNgan);
        PhieuKhamQuayThuocDto refreshedView = buildChiTietPhieuKhamWithKnownInvoice(pk, savedHd, tenThuNgan);
        HoaDonBm5Dto bm5 = buildHoaDonBm5(pk, savedHd, rawItems, cardRes, tenThuNgan, false);

        String msg = coDonThuoc
                ? "Thanh toán thành công hóa đơn " + savedHd.getMaHoaDon() + ". Đã mở khóa cấp phát thuốc (M06b)."
                : "Thanh toán thành công hóa đơn " + savedHd.getMaHoaDon() + " (Phiếu không có đơn thuốc).";
        return KetQuaThaoTacQuayThuocDto.ok(msg, refreshedView, bm5);
    }

    /**
     * M07 (GĐ3): Lấy thông tin Hóa đơn BM5 đã thanh toán để xem trước hoặc In lại từ M06b / phiếu hoàn tất.
     */
    @Transactional(readOnly = true)
    public HoaDonBm5Dto layHoaDonBm5(String maPhieuKhamRaw) {
        String maPhieuKham = requireCode(maPhieuKhamRaw, "Thiếu mã phiếu khám để in hóa đơn BM5.");

        PhieuKham pk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\"."));

        HoaDon hd = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham())
                .filter(h -> AppConstants.HD_DA_THANH_TOAN.equals(h.getTrangThai()))
                .orElseThrow(() -> new BusinessException("INVOICE_NOT_PAID",
                        "Phiếu khám \"" + pk.getMaPhieuKham() + "\" chưa có hóa đơn ở trạng thái 'Đã thanh toán'."));

        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        CardResolution cardRes = resolveCardForPatient(pk.getBenhNhan().getMaBenhNhan());
        String tenThuNgan = hd.getNhanVienThuNgan() != null ? hd.getNhanVienThuNgan().getHoTen() : "";

        return buildHoaDonBm5(pk, hd, rawItems, cardRes, tenThuNgan, true);
    }

    // =========================================================================
    // 3. UC15 (GĐ2 & GĐ3): CẤP PHÁT THUỐC TRỪ KHO (BR18) & BÁO BẤT THƯỜNG (BR19)
    // =========================================================================

    /**
     * UC15 (M06b): Xác nhận đã phát thuốc &amp; trừ tồn kho nguyên tử đúng 1 lần (BR10, BR18, BR20).
     * Ưu tiên gọi Stored Procedure {@code sp_PhatThuocVaTruKho} trên SQL Server;
     * dùng JPA PESSIMISTIC_WRITE + {@code AuditLogService} khi chạy test hoặc không bật SP.
     */
    @Transactional
    public KetQuaThaoTacQuayThuocDto xacNhanPhatThuoc(String maPhieuKhamRaw, String maNhanVien) {
        String maPhieuKham = requireCode(maPhieuKhamRaw, "Thiếu mã phiếu khám cần cấp phát thuốc.");
        requireCode(maNhanVien, "Không xác định được tài khoản nhân viên cấp phát.");

        PhieuKham pk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\"."));

        // Kiểm tra cứng BR10: Thu tiền trước - Phát thuốc sau
        HoaDon hd = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham()).orElse(null);
        if (hd == null || !AppConstants.HD_DA_THANH_TOAN.equals(hd.getTrangThai())) {
            throw new BusinessException("BR10_UNPAID",
                    "BR10: Hóa đơn chưa ở trạng thái 'Đã thanh toán'. Bắt buộc thu tiền trước khi cấp phát thuốc.");
        }

        // Kiểm tra nhánh ngoại lệ BR19 (Ex 2b) & trạng thái đơn
        if (AppConstants.DON_TAM_DUNG_XAC_NHAN.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("BR19_SUSPENDED",
                    "Đơn thuốc đang ở trạng thái 'Tạm dừng xác nhận' (BR19). Không được phép cấp phát cho tới khi bác sĩ xác nhận lại.");
        }
        if (AppConstants.DON_DA_PHAT_THUOC.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("BR18_ALREADY_DISPENSED",
                    "Đơn thuốc của phiếu \"" + pk.getMaPhieuKham() + "\" đã được cấp phát và trừ tồn kho trước đó (BR18).");
        }
        if (AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("NO_PRESCRIPTION",
                    "Phiếu khám không có đơn thuốc để cấp phát.");
        }
        if (!AppConstants.DON_CHO_PHAT_THUOC.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("INVALID_DISPENSE_STATE",
                    "Trạng thái đơn thuốc không hợp lệ để cấp phát: " + pk.getTrangThaiDon());
        }

        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        if (rawItems.isEmpty()) {
            throw new BusinessException("NO_PRESCRIPTION",
                    "Không tìm thấy danh sách thuốc chi tiết trong đơn.");
        }

        // Kiểm tra sớm danh sách thuốc thiếu tồn kho để báo chi tiết tên thuốc cho nhân viên (UC15-3a)
        validateSufficientStock(rawItems);

        if (shouldUseSqlServerStoredProc()) {
            executePhatThuocStoredProc(pk.getMaPhieuKham(), maNhanVien);
        } else {
            executePhatThuocViaJpaTransaction(pk.getMaPhieuKham(), maNhanVien, rawItems);
        }

        PhieuKham updatedPk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(pk.getMaPhieuKham())
                .orElse(pk);
        PhieuKhamQuayThuocDto refreshedView = buildChiTietPhieuKham(updatedPk);
        return KetQuaThaoTacQuayThuocDto.ok(
                "Đã xác nhận bàn giao thuốc và trừ tồn kho thành công cho phiếu " + updatedPk.getMaPhieuKham() + " (BR18).",
                refreshedView,
                null
        );
    }

    /**
     * UC15 (BR19): Nhân viên quầy thuốc báo đơn bất thường — không tự ý sửa đơn,
     * chuyển trạng thái sang {@code Tạm dừng xác nhận}, lưu {@code LyDoBatThuong} và ghi Audit Log BR20.
     */
    @Transactional
    public KetQuaThaoTacQuayThuocDto baoDonBatThuong(String maPhieuKhamRaw, String lyDoRaw, String maNhanVien) {
        String maPhieuKham = requireCode(maPhieuKhamRaw, "Thiếu mã phiếu khám cần báo bất thường.");
        requireCode(maNhanVien, "Không xác định được tài khoản nhân viên quầy thuốc.");

        String lyDo = (lyDoRaw == null) ? "" : lyDoRaw.trim();
        if (lyDo.isEmpty()) {
            throw new BusinessException("BR19_REASON_REQUIRED",
                    "Bắt buộc nhập lý do cụ thể khi báo đơn thuốc bất thường (BR19).");
        }
        if (lyDo.length() > 500) {
            lyDo = lyDo.substring(0, 500);
        }

        PhieuKham pk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\"."));

        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        boolean coDonThuoc = !AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rawItems.isEmpty();
        if (!coDonThuoc) {
            throw new BusinessException("NO_PRESCRIPTION",
                    "Phiếu khám không có đơn thuốc để báo bất thường.");
        }
        if (AppConstants.DON_DA_PHAT_THUOC.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("ALREADY_DISPENSED",
                    "Đơn thuốc đã được cấp phát hoàn tất — không thể chuyển sang 'Tạm dừng xác nhận'.");
        }
        if (AppConstants.DON_TAM_DUNG_XAC_NHAN.equals(pk.getTrangThaiDon())) {
            throw new BusinessException("ALREADY_SUSPENDED",
                    "Đơn thuốc này đã ở trạng thái 'Tạm dừng xác nhận' (BR19) trước đó.");
        }

        boolean daThanhToan = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham())
                .map(h -> AppConstants.HD_DA_THANH_TOAN.equals(h.getTrangThai()))
                .orElse(false);

        // Nếu đã thanh toán & đang 'Chờ phát thuốc' trên SQL Server -> gọi thẳng SP sp_BaoDonBatThuong (V3)
        if (shouldUseSqlServerStoredProc() && daThanhToan && AppConstants.DON_CHO_PHAT_THUOC.equals(pk.getTrangThaiDon())) {
            executeBaoDonBatThuongStoredProc(pk.getMaPhieuKham(), maNhanVien, lyDo);
        } else {
            executeBaoDonBatThuongViaJpaTransaction(pk.getMaPhieuKham(), maNhanVien, lyDo);
        }

        PhieuKham updatedPk = phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase(pk.getMaPhieuKham())
                .orElse(pk);
        PhieuKhamQuayThuocDto refreshedView = buildChiTietPhieuKham(updatedPk);
        return KetQuaThaoTacQuayThuocDto.ok(
                "Đã chuyển đơn thuốc " + updatedPk.getMaPhieuKham()
                        + " sang trạng thái 'Tạm dừng xác nhận' (BR19) và ghi nhật ký kiểm toán.",
                refreshedView,
                null
        );
    }

    // =========================================================================
    // 4. DỰNG VIEW MODEL & CÔNG THỨC TÍNH PHÍ QĐ1 / NFR05
    // =========================================================================

    @Transactional(readOnly = true)
    public PhieuKhamQuayThuocDto buildChiTietPhieuKham(PhieuKham pk) {
        Optional<HoaDon> hoaDonOpt = hoaDonRepository.findDetailByMaPhieuKham(pk.getMaPhieuKham());
        HoaDon paidHd = hoaDonOpt
                .filter(h -> AppConstants.HD_DA_THANH_TOAN.equals(h.getTrangThai()))
                .orElse(null);
        String tenThuNgan = (paidHd != null && paidHd.getNhanVienThuNgan() != null)
                ? paidHd.getNhanVienThuNgan().getHoTen()
                : null;
        return buildChiTietPhieuKhamWithKnownInvoice(pk, paidHd, tenThuNgan);
    }

    private PhieuKhamQuayThuocDto buildChiTietPhieuKhamWithKnownInvoice(
            PhieuKham pk, HoaDon paidHd, String tenThuNganOverride) {
        PhieuKhamQuayThuocDto dto = new PhieuKhamQuayThuocDto();
        BenhNhan bn = pk.getBenhNhan();

        dto.setMaPhieuKham(pk.getMaPhieuKham());
        dto.setNgayGioKham(pk.getNgayGioKham());
        dto.setMaBenhNhan(bn.getMaBenhNhan());
        dto.setHoTenBenhNhan(bn.getHoTen());
        dto.setSdtBenhNhan(bn.getSdtBenhNhan());

        if (pk.getChuyenKhoa() != null) {
            dto.setMaChuyenKhoa(pk.getChuyenKhoa().getMaChuyenKhoa());
            dto.setTenChuyenKhoa(pk.getChuyenKhoa().getTenChuyenKhoa());
        }
        if (pk.getBacSi() != null) {
            String trinhDo = pk.getBacSi().getTrinhDo();
            String hoTenBs = pk.getBacSi().getHoTen();
            dto.setTenBacSi((trinhDo != null && !trinhDo.isBlank()) ? (trinhDo + " " + hoTenBs) : hoTenBs);
        }

        dto.setTrieuChung(pk.getTrieuChung());
        dto.setChanDoan(pk.getChanDoan());
        dto.setTrangThaiDon(pk.getTrangThaiDon());
        dto.setLyDoBatThuong(pk.getLyDoBatThuong());
        dto.setThoiGianPhatThuoc(pk.getThoiGianPhatThuoc());
        if (pk.getNhanVienPhatThuoc() != null) {
            dto.setTenNhanVienPhatThuoc(pk.getNhanVienPhatThuoc().getHoTen());
        }

        // 1. Tra cứu thẻ bảo hiểm — thẻ hết hạn tự động chuyển sang KBH (0%)
        CardResolution cardRes = resolveCardForPatient(bn.getMaBenhNhan());
        if (cardRes.card() != null) {
            dto.setMaTheTu(cardRes.card().getMaTheTu());
            dto.setTrangThaiTheBH(cardRes.card().getTrangThai());
            dto.setTheHetHan(cardRes.expired());
        }

        // 2. Nạp chi tiết đơn thuốc & đơn giá đóng băng (BR09, FR31, FR36, FR37)
        List<ChiTietDonThuoc> rawItems = chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc(pk.getMaPhieuKham());
        boolean coDonThuoc = !AppConstants.TrangThaiDon.KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rawItems.isEmpty();
        dto.setCoDonThuoc(coDonThuoc);

        List<ChiTietThuocViewDto> drugDtos = new ArrayList<>();
        List<String> sumParts = new ArrayList<>();
        BigDecimal tongTienThuoc = BigDecimal.ZERO;
        boolean thieuDonGiaThuoc = false;
        boolean thieuTonKhoBatKy = false;

        int stt = 1;
        for (ChiTietDonThuoc ct : rawItems) {
            ChiTietThuocViewDto itemDto = mapChiTietThuoc(stt++, ct);
            drugDtos.add(itemDto);

            if (itemDto.isThieuDonGia()) {
                thieuDonGiaThuoc = true;
            } else {
                tongTienThuoc = tongTienThuoc.add(itemDto.getThanhTien());
                sumParts.add(CurrencyFormatUtils.formatNumber(itemDto.getThanhTien()));
            }
            if (!itemDto.isDuTonKho()) {
                thieuTonKhoBatKy = true;
            }
        }
        dto.setDanhSachThuoc(drugDtos);
        dto.setThieuTonKhoBatKy(thieuTonKhoBatKy);

        if (coDonThuoc && !thieuDonGiaThuoc && !sumParts.isEmpty()) {
            if (sumParts.size() == 1) {
                dto.setBieuThucTongTienThuoc(CurrencyFormatUtils.formatVnd(tongTienThuoc));
            } else {
                dto.setBieuThucTongTienThuoc(
                        String.join(" + ", sumParts) + " = " + CurrencyFormatUtils.formatVnd(tongTienThuoc));
            }
        } else if (!coDonThuoc) {
            dto.setBieuThucTongTienThuoc("0 VNĐ (Phiếu khám không kê đơn thuốc)");
        }

        // 3. Kiểm tra Hóa đơn hiện có & tính chi phí (QĐ1, BR08, BR11-15, NFR05)
        boolean daThanhToan = paidHd != null && AppConstants.TrangThaiHoaDon.DA_THANH_TOAN.equals(paidHd.getTrangThai());
        dto.setDaThanhToan(daThanhToan);

        ChiPhiTamTinhDto chiPhi;
        if (daThanhToan) {
            chiPhi = buildChiPhiTuHoaDonDaThanhToan(paidHd, tenThuNganOverride);
        } else {
            BigDecimal tienKham = pk.getDonGiaKhamTaiThoiDiem();
            boolean thieuDonGiaKham = (tienKham == null || tienKham.compareTo(BigDecimal.ZERO) < 0);
            chiPhi = tinhChiPhiTamTinh(
                    tienKham,
                    coDonThuoc ? tongTienThuoc : BigDecimal.ZERO,
                    cardRes.effectivePlan(),
                    thieuDonGiaKham,
                    thieuDonGiaThuoc
            );
        }
        dto.setChiPhi(chiPhi);

        // 4. Điều phối trạng thái khung M06a / M06b theo Flowchart 5a/5b & BR10 / BR19
        applyScreenStateRouting(dto);
        return dto;
    }

    /**
     * Công thức tính viện phí chuẩn QĐ1 + BR11–BR15 + NFR05:
     * giữ số thập phân bước trung gian -> áp trần -> làm tròn 1 lần HALF_UP -> ThucThu = T - B.
     */
    public ChiPhiTamTinhDto tinhChiPhiTamTinh(
            BigDecimal tienKham,
            BigDecimal tienThuoc,
            LoaiBaoHiem loaiBH,
            boolean thieuDonGiaKham,
            boolean thieuDonGiaThuoc) {

        ChiPhiTamTinhDto dto = new ChiPhiTamTinhDto();
        dto.setDaThanhToan(false);

        if (loaiBH != null) {
            dto.setMaLoaiBH(loaiBH.getMaLoaiBH());
            dto.setTenLoaiBH(loaiBH.getTenLoaiBH());
            dto.setTyLeChiTra(loaiBH.getTyLeChiTra() != null ? loaiBH.getTyLeChiTra() : BigDecimal.ZERO);
            dto.setMucToiDa(loaiBH.getMucToiDa() != null ? loaiBH.getMucToiDa() : BigDecimal.ZERO);
        } else {
            dto.setMaLoaiBH(AppConstants.MaLoaiBH.KHONG_BH);
            dto.setTenLoaiBH("Không bảo hiểm");
            dto.setTyLeChiTra(BigDecimal.ZERO);
            dto.setMucToiDa(BigDecimal.ZERO);
        }

        if (thieuDonGiaKham || thieuDonGiaThuoc) {
            dto.setThieuDonGia(true);
            if (thieuDonGiaKham && thieuDonGiaThuoc) {
                dto.setLyDoThieuDonGia("Thiếu đơn giá chuyên khoa và đơn giá thuốc — không thể xuất hóa đơn (UC14-1b).");
            } else if (thieuDonGiaKham) {
                dto.setLyDoThieuDonGia("Thiếu dữ liệu đơn giá khám chuyên khoa — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b).");
            } else {
                dto.setLyDoThieuDonGia("Thiếu dữ liệu đơn giá của một số thuốc trong đơn — vui lòng báo Nhân viên quản lý kiểm tra (UC14-1b).");
            }
        }

        BigDecimal safeTienKham = (tienKham == null || tienKham.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO : tienKham.setScale(0, RoundingMode.HALF_UP);
        BigDecimal safeTienThuoc = (tienThuoc == null || tienThuoc.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO : tienThuoc.setScale(0, RoundingMode.HALF_UP);

        BigDecimal tongChiPhi = safeTienKham.add(safeTienThuoc);

        // NFR05: Tính trung gian thập phân tuyệt đối (không làm tròn trước khi áp trần)
        BigDecimal rawBh = tongChiPhi.multiply(dto.getTyLeChiTra()).movePointLeft(2);
        BigDecimal cappedBh = rawBh.min(dto.getMucToiDa()).min(tongChiPhi).max(BigDecimal.ZERO);
        BigDecimal tienBHChiTra = cappedBh.setScale(0, RoundingMode.HALF_UP);
        BigDecimal tienBNThucThu = tongChiPhi.subtract(tienBHChiTra);

        dto.setTienKham(safeTienKham);
        dto.setTienThuoc(safeTienThuoc);
        dto.setTongChiPhi(tongChiPhi);
        dto.setTienBHChiTra(tienBHChiTra);
        dto.setTienBNThucThu(tienBNThucThu);

        return dto;
    }

    // =========================================================================
    // 5. CÁC HÀM THỰC THI STORED PROCEDURE / JPA FALLBACK & HELPER NỘI BỘ
    // =========================================================================

    private void executePhatThuocStoredProc(String maPhieuKham, String maNhanVien) {
        try {
            SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
                    .withProcedureName("sp_PhatThuocVaTruKho")
                    .withoutProcedureColumnMetaDataAccess()
                    .declareParameters(
                            new SqlParameter("MaPhieuKham", Types.VARCHAR),
                            new SqlParameter("MaNhanVien", Types.VARCHAR)
                    );
            Map<String, Object> params = new HashMap<>();
            params.put("MaPhieuKham", maPhieuKham);
            params.put("MaNhanVien", maNhanVien);
            call.execute(params);
            if (entityManager != null) {
                entityManager.clear();
            }
        } catch (DataAccessException ex) {
            throw translateSqlProcException(ex, "Không thể xác nhận phát thuốc & trừ tồn kho.");
        }
    }

    private void executePhatThuocViaJpaTransaction(String maPhieuKham, String maNhanVien, List<ChiTietDonThuoc> rawItems) {
        PhieuKham lockedPk = phieuKhamRepository.findByIdForUpdate(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\"."));

        if (!AppConstants.DON_CHO_PHAT_THUOC.equals(lockedPk.getTrangThaiDon())) {
            throw new BusinessException("BR18_ALREADY_DISPENSED",
                    "Phiếu khám không còn ở trạng thái 'Chờ phát thuốc' (có thể đã được cấp phát trước đó).");
        }

        List<String> maThuocList = rawItems.stream()
                .map(ct -> ct.getThuoc().getMaThuoc())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        List<Thuoc> lockedDrugs = thuocRepository.findAllByIdInForUpdate(maThuocList);
        Map<String, Thuoc> drugById = lockedDrugs.stream()
                .collect(Collectors.toMap(Thuoc::getMaThuoc, t -> t));

        Map<String, Object> oldStockSnapshot = new LinkedHashMap<>();
        oldStockSnapshot.put("trangThaiDon", lockedPk.getTrangThaiDon());
        Map<String, Integer> tonKhoCu = new LinkedHashMap<>();

        List<String> deficits = new ArrayList<>();
        for (ChiTietDonThuoc ct : rawItems) {
            String maThuoc = ct.getThuoc().getMaThuoc();
            Thuoc lockedDrug = drugById.getOrDefault(maThuoc, ct.getThuoc());
            int tonHienTai = lockedDrug.getSoLuongTon() == null ? 0 : lockedDrug.getSoLuongTon();
            int slKe = ct.getTongSoLuong() == null ? 0 : ct.getTongSoLuong();
            tonKhoCu.put(maThuoc, tonHienTai);
            if (tonHienTai < slKe) {
                deficits.add(lockedDrug.getTenThuoc() + " (cần " + slKe + ", tồn " + tonHienTai + ")");
            }
        }
        if (!deficits.isEmpty()) {
            throw new BusinessException("UC15_INSUFFICIENT_STOCK",
                    "Không đủ tồn kho để cấp phát (UC15-3a): " + String.join("; ", deficits) + ".");
        }
        oldStockSnapshot.put("tonKho", tonKhoCu);

        // Trừ tồn kho nguyên tử đúng 1 lần (BR18)
        Map<String, Integer> tonKhoMoi = new LinkedHashMap<>();
        List<Thuoc> toSave = new ArrayList<>();
        for (ChiTietDonThuoc ct : rawItems) {
            String maThuoc = ct.getThuoc().getMaThuoc();
            Thuoc lockedDrug = drugById.getOrDefault(maThuoc, ct.getThuoc());
            int newQty = lockedDrug.getSoLuongTon() - ct.getTongSoLuong();
            lockedDrug.setSoLuongTon(newQty);
            tonKhoMoi.put(maThuoc, newQty);
            toSave.add(lockedDrug);
        }
        thuocRepository.saveAll(toSave);

        LocalDateTime now = LocalDateTime.now();
        lockedPk.setTrangThaiDon(AppConstants.DON_DA_PHAT_THUOC);
        lockedPk.setNhanVienPhatThuoc(taiKhoanNhanVienRepository.getReferenceById(maNhanVien));
        lockedPk.setThoiGianPhatThuoc(now);
        phieuKhamRepository.save(lockedPk);

        Map<String, Object> newStockSnapshot = new LinkedHashMap<>();
        newStockSnapshot.put("trangThaiDon", AppConstants.DON_DA_PHAT_THUOC);
        newStockSnapshot.put("thoiGianPhatThuoc", now);
        newStockSnapshot.put("tonKho", tonKhoMoi);

        auditLogService.logUc15PhatThuoc(
                maNhanVien,
                maPhieuKham,
                oldStockSnapshot,
                newStockSnapshot,
                "Đã bàn giao đủ " + rawItems.size() + " loại thuốc và trừ tồn kho (BR18)"
        );
    }

    private void executeBaoDonBatThuongStoredProc(String maPhieuKham, String maNhanVien, String lyDo) {
        try {
            SimpleJdbcCall call = new SimpleJdbcCall(jdbcTemplate)
                    .withProcedureName("sp_BaoDonBatThuong")
                    .withoutProcedureColumnMetaDataAccess()
                    .declareParameters(
                            new SqlParameter("MaPhieuKham", Types.VARCHAR),
                            new SqlParameter("MaNhanVien", Types.VARCHAR),
                            new SqlParameter("LyDoBatThuong", Types.NVARCHAR)
                    );
            Map<String, Object> params = new HashMap<>();
            params.put("MaPhieuKham", maPhieuKham);
            params.put("MaNhanVien", maNhanVien);
            params.put("LyDoBatThuong", lyDo);
            call.execute(params);
            if (entityManager != null) {
                entityManager.clear();
            }
        } catch (DataAccessException ex) {
            throw translateSqlProcException(ex, "Không thể báo đơn thuốc bất thường.");
        }
    }

    private void executeBaoDonBatThuongViaJpaTransaction(String maPhieuKham, String maNhanVien, String lyDo) {
        PhieuKham lockedPk = phieuKhamRepository.findByIdForUpdate(maPhieuKham)
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám mã \"" + maPhieuKham + "\"."));

        String oldTrangThai = lockedPk.getTrangThaiDon();
        lockedPk.setTrangThaiDon(AppConstants.DON_TAM_DUNG_XAC_NHAN);
        lockedPk.setLyDoBatThuong(lyDo);
        phieuKhamRepository.save(lockedPk);

        Map<String, Object> oldSnap = Map.of("trangThaiDon", oldTrangThai);
        Map<String, Object> newSnap = Map.of(
                "trangThaiDon", AppConstants.DON_TAM_DUNG_XAC_NHAN,
                "lyDoBatThuong", lyDo
        );

        auditLogService.logUc15BaoDonBatThuong(
                maNhanVien,
                maPhieuKham,
                oldSnap,
                newSnap,
                lyDo
        );
    }

    private void validateSufficientStock(List<ChiTietDonThuoc> rawItems) {
        List<String> deficits = new ArrayList<>();
        for (ChiTietDonThuoc ct : rawItems) {
            int ton = (ct.getThuoc() != null && ct.getThuoc().getSoLuongTon() != null)
                    ? ct.getThuoc().getSoLuongTon() : 0;
            int sl = ct.getTongSoLuong() == null ? 0 : ct.getTongSoLuong();
            if (ton < sl) {
                String ten = ct.getThuoc() != null ? ct.getThuoc().getTenThuoc() : "Thuốc";
                deficits.add(ten + " (cần " + sl + ", tồn " + ton + ")");
            }
        }
        if (!deficits.isEmpty()) {
            throw new BusinessException("UC15_INSUFFICIENT_STOCK",
                    "Không đủ tồn kho để cấp phát (UC15-3a): " + String.join("; ", deficits) + ".");
        }
    }

    private BusinessException translateSqlProcException(DataAccessException ex, String fallbackMsg) {
        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        if (root instanceof SQLException sqlEx) {
            int code = sqlEx.getErrorCode();
            if (code == 50001) {
                return new BusinessException("BR10_OR_STATE_INVALID", sqlEx.getMessage());
            }
            if (code == 50002) {
                return new BusinessException("UC15_INSUFFICIENT_STOCK", sqlEx.getMessage());
            }
            if (code == 50003) {
                return new BusinessException("BR19_REASON_REQUIRED", sqlEx.getMessage());
            }
            if (code == 50004) {
                return new BusinessException("BR19_STATE_INVALID", sqlEx.getMessage());
            }
        }
        return new BusinessException("PHARMACY_TX_ERROR", fallbackMsg + " (" + root.getMessage() + ")");
    }

    private boolean shouldUseSqlServerStoredProc() {
        if (jdbcTemplate == null || dataSource == null) {
            return false;
        }
        if ("true".equalsIgnoreCase(useStoredProcMode)) {
            return true;
        }
        if ("false".equalsIgnoreCase(useStoredProcMode)) {
            return false;
        }
        try (Connection conn = dataSource.getConnection()) {
            String product = conn.getMetaData().getDatabaseProductName();
            return product != null && product.toLowerCase(Locale.ROOT).contains("sql server");
        } catch (SQLException ex) {
            return false;
        }
    }

    private String generateMaHoaDon(LocalDateTime now) {
        String prefix = "HD-" + now.format(HD_DATE_FMT) + "-";
        List<String> latest = hoaDonRepository.findMaHoaDonByPrefixOrderByDesc(prefix, PageRequest.of(0, 1));
        int nextSeq = 1;
        if (latest != null && !latest.isEmpty()) {
            String lastCode = latest.get(0);
            if (lastCode != null && lastCode.length() > prefix.length()) {
                try {
                    nextSeq = Integer.parseInt(lastCode.substring(prefix.length())) + 1;
                } catch (NumberFormatException ignored) {
                    nextSeq = 1;
                }
            }
        }
        return String.format("%s%03d", prefix, nextSeq);
    }

    private HoaDonBm5Dto buildHoaDonBm5(
            PhieuKham pk,
            HoaDon hd,
            List<ChiTietDonThuoc> rawItems,
            CardResolution cardRes,
            String tenThuNgan,
            boolean inLai) {

        HoaDonBm5Dto bm5 = new HoaDonBm5Dto();
        bm5.setMaHoaDon(hd.getMaHoaDon());
        bm5.setMaPhieuKham(pk.getMaPhieuKham());
        bm5.setNgayThanhToan(hd.getNgayThanhToan());
        bm5.setTrangThai(hd.getTrangThai());

        BenhNhan bn = pk.getBenhNhan();
        bm5.setMaBenhNhan(bn.getMaBenhNhan());
        bm5.setHoTenBenhNhan(bn.getHoTen());
        bm5.setSdtBenhNhan(bn.getSdtBenhNhan());
        if (cardRes.card() != null) {
            bm5.setMaTheTu(cardRes.card().getMaTheTu());
            bm5.setTheHetHan(cardRes.expired());
        }

        if (pk.getChuyenKhoa() != null) {
            bm5.setTenChuyenKhoa(pk.getChuyenKhoa().getTenChuyenKhoa());
        }
        if (pk.getBacSi() != null) {
            String td = pk.getBacSi().getTrinhDo();
            bm5.setTenBacSi((td != null && !td.isBlank()) ? (td + " " + pk.getBacSi().getHoTen()) : pk.getBacSi().getHoTen());
        }
        bm5.setChanDoan(pk.getChanDoan());

        if (hd.getLoaiBaoHiem() != null) {
            bm5.setMaLoaiBH(hd.getLoaiBaoHiem().getMaLoaiBH());
            bm5.setTenLoaiBH(hd.getLoaiBaoHiem().getTenLoaiBH());
        }
        bm5.setTyLeChiTraApDung(hd.getTyLeChiTraApDung());
        bm5.setMucToiDaApDung(hd.getMucToiDaApDung());

        bm5.setTienKham(hd.getTienKham());
        bm5.setTienThuoc(hd.getTienThuoc());
        bm5.setTongChiPhi(hd.getTongChiPhi());
        bm5.setTienBHChiTra(hd.getTienBHChiTra());
        bm5.setTienBNThucThu(hd.getTienBNThucThu());

        bm5.setTenNhanVienThuNgan(tenThuNgan);
        bm5.setTrangThaiDon(pk.getTrangThaiDon());

        boolean coDonThuoc = !AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rawItems.isEmpty();
        bm5.setCoDonThuoc(coDonThuoc);
        bm5.setMoKhoaPhatThuoc(coDonThuoc && AppConstants.DON_CHO_PHAT_THUOC.equals(pk.getTrangThaiDon()));
        bm5.setInLai(inLai);

        List<ChiTietThuocViewDto> drugViews = new ArrayList<>();
        if (coDonThuoc) {
            int stt = 1;
            for (ChiTietDonThuoc ct : rawItems) {
                drugViews.add(mapChiTietThuoc(stt++, ct));
            }
        }
        bm5.setDanhSachThuoc(drugViews);
        return bm5;
    }

    private ChiPhiTamTinhDto buildChiPhiTuHoaDonDaThanhToan(HoaDon hd, String tenThuNganOverride) {
        ChiPhiTamTinhDto dto = new ChiPhiTamTinhDto();
        dto.setDaThanhToan(true);
        dto.setMaHoaDon(hd.getMaHoaDon());
        dto.setNgayThanhToan(hd.getNgayThanhToan());
        if (tenThuNganOverride != null && !tenThuNganOverride.isBlank()) {
            dto.setTenThuNgan(tenThuNganOverride);
        } else if (hd.getNhanVienThuNgan() != null) {
            dto.setTenThuNgan(hd.getNhanVienThuNgan().getHoTen());
        }
        dto.setTienKham(hd.getTienKham());
        dto.setTienThuoc(hd.getTienThuoc());
        dto.setTongChiPhi(hd.getTongChiPhi());

        if (hd.getLoaiBaoHiem() != null) {
            dto.setMaLoaiBH(hd.getLoaiBaoHiem().getMaLoaiBH());
            dto.setTenLoaiBH(hd.getLoaiBaoHiem().getTenLoaiBH());
        }
        dto.setTyLeChiTra(hd.getTyLeChiTraApDung());
        dto.setMucToiDa(hd.getMucToiDaApDung());
        dto.setTienBHChiTra(hd.getTienBHChiTra());
        dto.setTienBNThucThu(hd.getTienBNThucThu());
        dto.setThieuDonGia(false);
        return dto;
    }

    private void applyScreenStateRouting(PhieuKhamQuayThuocDto dto) {
        String trangThaiDon = dto.getTrangThaiDon();
        boolean daTT = dto.isDaThanhToan();
        boolean coDon = dto.isCoDonThuoc();

        if (AppConstants.TrangThaiDon.TAM_DUNG_XAC_NHAN.equals(trangThaiDon)) {
            // BR19 (Ex 2b): Khóa cả cấp phát lẫn thanh toán cho đến khi bác sĩ xác nhận lại đơn
            dto.setTrangThaiManHinh(TrangThaiManHinh.TAM_DUNG_BR19);
            dto.setTamDungBatThuong(true);
            dto.setChoPhepThanhToan(false);
            dto.setChoPhepPhatThuoc(false);
            dto.setDangKhoaPhatThuoc(true);
            dto.setDaHoanTat(false);
            dto.setCanhBaoTrangThai("Đơn thuốc đang ở trạng thái 'Tạm dừng xác nhận' (BR19). "
                    + "Vui lòng liên hệ bác sĩ lập đơn xác nhận lại trước khi tiếp tục.");
            return;
        }

        if (!daTT) {
            dto.setTrangThaiManHinh(TrangThaiManHinh.M06A_CHO_THANH_TOAN);
            dto.setChoPhepThanhToan(!dto.getChiPhi().isThieuDonGia());
            dto.setChoPhepPhatThuoc(false);
            dto.setDangKhoaPhatThuoc(true);
            dto.setTamDungBatThuong(false);
            dto.setDaHoanTat(false);
            if (dto.getChiPhi().isThieuDonGia()) {
                dto.setCanhBaoTrangThai(dto.getChiPhi().getLyDoThieuDonGia());
            } else if (dto.isTheHetHan()) {
                dto.setCanhBaoTrangThai("Thẻ bảo hiểm của bệnh nhân đã hết hiệu lực — hệ thống tự động áp dụng mức Không bảo hiểm (0%).");
            }
            return;
        }

        if (coDon && AppConstants.TrangThaiDon.CHO_PHAT_THUOC.equals(trangThaiDon)) {
            dto.setTrangThaiManHinh(TrangThaiManHinh.M06B_CHO_PHAT_THUOC);
            dto.setChoPhepThanhToan(false);
            dto.setChoPhepPhatThuoc(true);
            dto.setDangKhoaPhatThuoc(false);
            dto.setTamDungBatThuong(false);
            dto.setDaHoanTat(false);
            if (dto.isThieuTonKhoBatKy()) {
                dto.setCanhBaoTrangThai("Cảnh báo tồn kho (UC15-3a): Có thuốc trong đơn không đủ số lượng tồn kho để cấp phát.");
            }
            return;
        }

        dto.setTrangThaiManHinh(TrangThaiManHinh.DA_HOAN_TAT);
        dto.setChoPhepThanhToan(false);
        dto.setChoPhepPhatThuoc(false);
        dto.setDangKhoaPhatThuoc(true);
        dto.setTamDungBatThuong(false);
        dto.setDaHoanTat(true);
        dto.setCanhBaoTrangThai("Phiếu khám này đã hoàn tất quy trình thanh toán"
                + (coDon ? " và cấp phát thuốc" : " (không có đơn thuốc)")
                + " trước đó (UC13-2a).");
    }

    private ChiTietThuocViewDto mapChiTietThuoc(int stt, ChiTietDonThuoc ct) {
        ChiTietThuocViewDto item = new ChiTietThuocViewDto();
        Thuoc thuoc = ct.getThuoc();

        item.setStt(stt);
        item.setMaCTDonThuoc(ct.getMaCTDonThuoc());
        item.setMaThuoc(thuoc.getMaThuoc());
        item.setTenThuoc(thuoc.getTenThuoc());
        item.setDonViTinh(thuoc.getDonViTinh());
        item.setTongSoLuong(ct.getTongSoLuong());

        item.setLieuSang(ct.getLieuSang());
        item.setLieuTrua(ct.getLieuTrua());
        item.setLieuChieu(ct.getLieuChieu());
        item.setLieuToi(ct.getLieuToi());
        item.setThoiDiemUong(ct.getThoiDiemUong());

        BigDecimal donGia = ct.getDonGiaTaiThoiDiem();
        if (donGia == null || donGia.compareTo(BigDecimal.ZERO) < 0 || ct.getTongSoLuong() == null) {
            item.setThieuDonGia(true);
            item.setDonGiaTaiThoiDiem(null);
            item.setThanhTien(BigDecimal.ZERO);
        } else {
            item.setThieuDonGia(false);
            item.setDonGiaTaiThoiDiem(donGia);
            item.setThanhTien(donGia.multiply(BigDecimal.valueOf(ct.getTongSoLuong())));
        }

        int tonKho = (thuoc.getSoLuongTon() == null) ? 0 : thuoc.getSoLuongTon();
        int slKe = (ct.getTongSoLuong() == null) ? 0 : ct.getTongSoLuong();
        item.setSoLuongTon(tonKho);
        item.setDuTonKho(tonKho >= slKe);

        if (tonKho <= AppConstants.NguongTonKho.HET_HANG) {
            item.setTrangThaiTonKho("HET_HANG");
        } else if (tonKho < slKe) {
            item.setTrangThaiTonKho("THIEU_KHO");
        } else if (tonKho <= AppConstants.NguongTonKho.SAP_HET_TOI_DA) {
            item.setTrangThaiTonKho("SAP_HET");
        } else {
            item.setTrangThaiTonKho("BINH_THUONG");
        }

        return item;
    }

    private record CardResolution(TheBaoHiem card, boolean expired, LoaiBaoHiem effectivePlan) {
    }

    /**
     * Tra cứu thẻ bảo hiểm của bệnh nhân và xác định gói BH hiệu lực thực tế:
     * nếu thẻ đã 'Hết hiệu lực' hoặc quá {@code NgayHetHan}, bắt buộc áp dụng gói {@code KBH} (0%).
     */
    private CardResolution resolveCardForPatient(String maBenhNhan) {
        List<TheBaoHiem> theList = theBaoHiemRepository.findByMaBenhNhanPrioritizingActive(
                maBenhNhan, AppConstants.TrangThaiTheBH.DANG_HIEU_LUC);
        TheBaoHiem card = theList.isEmpty() ? null : theList.get(0);

        boolean expired = false;
        if (card != null) {
            expired = !AppConstants.TrangThaiTheBH.DANG_HIEU_LUC.equals(card.getTrangThai())
                    || (card.getNgayHetHan() != null && card.getNgayHetHan().isBefore(LocalDate.now()));
        }

        LoaiBaoHiem effectivePlan;
        if (card != null && !expired && card.getLoaiBaoHiem() != null) {
            effectivePlan = card.getLoaiBaoHiem();
        } else {
            effectivePlan = loaiBaoHiemRepository.findById(AppConstants.MaLoaiBH.KHONG_BH).orElse(null);
        }
        return new CardResolution(card, expired, effectivePlan);
    }

    private String resolveEmployeeName(String maNhanVien, TaiKhoanNhanVien ref) {
        try {
            if (ref != null && ref.getHoTen() != null && !ref.getHoTen().isBlank()) {
                return ref.getHoTen();
            }
        } catch (Exception ignored) {
            // Proxy chưa khởi tạo -> tra DB
        }
        return taiKhoanNhanVienRepository.findById(maNhanVien)
                .map(TaiKhoanNhanVien::getHoTen)
                .orElse(maNhanVien);
    }

    private String requireCode(String raw, String message) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("INVALID_PARAM", message);
        }
        return raw.trim();
    }

    private List<PhieuKhamLookupItemDto> buildLookupSummaryList(List<PhieuKham> phieuKhams) {
        if (phieuKhams.isEmpty()) {
            return List.of();
        }

        List<String> maPkList = phieuKhams.stream()
                .map(PhieuKham::getMaPhieuKham)
                .collect(Collectors.toList());
        Set<String> maBnSet = phieuKhams.stream()
                .map(pk -> pk.getBenhNhan().getMaBenhNhan())
                .collect(Collectors.toSet());

        Map<String, HoaDon> hoaDonByPk = new HashMap<>();
        for (HoaDon hd : hoaDonRepository.findByMaPhieuKhamIn(maPkList)) {
            hoaDonByPk.put(hd.getPhieuKham().getMaPhieuKham(), hd);
        }

        Map<String, String> maTheByBn = new HashMap<>();
        for (TheBaoHiem tbh : theBaoHiemRepository.findByMaBenhNhanInPrioritizingActive(
                maBnSet, AppConstants.TrangThaiTheBH.DANG_HIEU_LUC)) {
            maTheByBn.putIfAbsent(tbh.getBenhNhan().getMaBenhNhan(), tbh.getMaTheTu());
        }

        List<PhieuKhamLookupItemDto> list = new ArrayList<>(phieuKhams.size());
        for (PhieuKham pk : phieuKhams) {
            PhieuKhamLookupItemDto item = new PhieuKhamLookupItemDto();
            item.setMaPhieuKham(pk.getMaPhieuKham());
            item.setNgayGioKham(pk.getNgayGioKham());
            item.setHoTenBenhNhan(pk.getBenhNhan().getHoTen());
            item.setSdtBenhNhan(pk.getBenhNhan().getSdtBenhNhan());
            item.setMaTheTu(maTheByBn.getOrDefault(pk.getBenhNhan().getMaBenhNhan(), ""));
            item.setTenChuyenKhoa(pk.getChuyenKhoa() != null ? pk.getChuyenKhoa().getTenChuyenKhoa() : "");
            item.setChanDoan(pk.getChanDoan());
            item.setTrangThaiDon(pk.getTrangThaiDon());

            HoaDon hd = hoaDonByPk.get(pk.getMaPhieuKham());
            boolean paid = hd != null && AppConstants.TrangThaiHoaDon.DA_THANH_TOAN.equals(hd.getTrangThai());
            item.setDaThanhToan(paid);
            item.setTrangThaiThanhToan(paid
                    ? AppConstants.TrangThaiHoaDon.DA_THANH_TOAN
                    : AppConstants.TrangThaiHoaDon.CHUA_THANH_TOAN);
            list.add(item);
        }
        return list;
    }

    private PhieuKham selectTargetPhieuKham(
            List<PhieuKham> matches,
            List<PhieuKhamLookupItemDto> summaries,
            String maChon) {

        if (!maChon.isEmpty()) {
            for (PhieuKham pk : matches) {
                if (pk.getMaPhieuKham().equalsIgnoreCase(maChon)) {
                    return pk;
                }
            }
        }

        for (int i = 0; i < matches.size(); i++) {
            PhieuKhamLookupItemDto s = summaries.get(i);
            boolean pendingPayment = !s.isDaThanhToan();
            boolean pendingDispense = s.isDaThanhToan()
                    && AppConstants.TrangThaiDon.CHO_PHAT_THUOC.equals(s.getTrangThaiDon());
            if (pendingPayment || pendingDispense) {
                return matches.get(i);
            }
        }

        return matches.get(0);
    }
}
