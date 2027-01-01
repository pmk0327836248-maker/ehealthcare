package com.ehealthcare.ehealthcare.service.clinic;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.clinic.MedicineSearchDto;
import com.ehealthcare.ehealthcare.dto.clinic.PhieuKhamBm4Dto;
import com.ehealthcare.ehealthcare.dto.clinic.PrescriptionItemRequest;
import com.ehealthcare.ehealthcare.dto.clinic.SavePhieuKhamRequest;
import com.ehealthcare.ehealthcare.dto.realtime.QueueRealtimePayload;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.LuotDangKy;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import com.ehealthcare.ehealthcare.repository.ChiTietDonThuocRepository;
import com.ehealthcare.ehealthcare.repository.PhieuKhamRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.repository.ThuocRepository;
import com.ehealthcare.ehealthcare.service.kiosk.KioskGreetingHelper;
import com.ehealthcare.ehealthcare.service.realtime.QueueRealtimeService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dịch vụ nghiệp vụ Lập phiếu khám bệnh (UC10) &amp; Kê đơn thuốc 4 buổi (UC11) — Flowchart 3.
 * (Thành viên 2 phụ trách — khớp 100% lược đồ V1__init_schema.sql &amp; AppConstants của Me).
 */
@Service
@RequiredArgsConstructor
public class ClinicExamService {

    public static final BigDecimal DOSE_STEP = new BigDecimal("0.5");
    public static final BigDecimal MAX_SESSION_DOSE = new BigDecimal("999.5");
    private static final DateTimeFormatter CODE_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @PersistenceContext
    private EntityManager entityManager;

    private final PhieuKhamRepository phieuKhamRepository;
    private final ChiTietDonThuocRepository chiTietDonThuocRepository;
    private final ThuocRepository thuocRepository;
    private final TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;
    private final ClinicAuditHelper clinicAuditHelper;
    private final KioskGreetingHelper greetingHelper;
    private final QueueRealtimeService queueRealtimeService;

    @Transactional(readOnly = true)
    public List<MedicineSearchDto> searchActiveMedicines(String keyword) {
        String clean = keyword == null ? "" : keyword.trim().toLowerCase();
        String jpql = "SELECT t FROM Thuoc t " +
                "WHERE t.trangThai = :active " +
                (clean.isEmpty()
                        ? ""
                        : "AND (LOWER(t.tenThuoc) LIKE :kw OR LOWER(t.maThuoc) LIKE :kw) ") +
                "ORDER BY t.tenThuoc ASC";

        var query = entityManager.createQuery(jpql, Thuoc.class)
                .setParameter("active", AppConstants.DM_DANG_SU_DUNG)
                .setMaxResults(25);
        if (!clean.isEmpty()) {
            query.setParameter("kw", "%" + clean + "%");
        }

        return query.getResultList().stream()
                .map(t -> new MedicineSearchDto(
                        t.getMaThuoc(),
                        t.getTenThuoc(),
                        t.getDonViTinh(),
                        t.getDonGia(),
                        t.getSoLuongTon()
                ))
                .toList();
    }

    /**
     * UC10 &amp; UC11 (Flowchart 3): Lưu Phiếu khám bệnh &amp; Chi tiết đơn thuốc trong 1 Transaction.
     * - FR26: Bắt buộc nhập Chẩn đoán.
     * - BR08: Đóng băng {@code DonGiaKhamTaiThoiDiem}.
     * - UC10 Alt 3a: Hỗ trợ 'Không có đơn' ({@code AppConstants.DON_KHONG_CO_DON}).
     * - BR09: Chỉ thuốc 'Đang sử dụng', TongSoLuong &gt; 0, liều 4 buổi bước 0.5, tổng &gt; 0, Trước/Sau ăn, đóng băng đơn giá kê.
     * - BR20: Ghi {@code NhatKyHeThong} đúng giá trị CHECK SQL ({@code Lập phiếu khám}, {@code Kê đơn thuốc}).
     */
    @Transactional
    public PhieuKhamBm4Dto savePhieuKhamAndDonThuoc(SavePhieuKhamRequest request,
                                                    BacSi bacSi,
                                                    String maNhanVien) {
        if (request == null || request.getMaLuotDK() == null) {
            throw new BusinessException("TURN_REQUIRED", "Không xác định được lượt khám đang thực hiện.");
        }

        if (request.getChanDoan() == null || request.getChanDoan().isBlank()) {
            throw new BusinessException("FR26_DIAGNOSIS_REQUIRED",
                    "FR26: Bắt buộc nhập Kết luận chẩn đoán trước khi lưu phiếu khám bệnh.");
        }

        LuotDangKy turn = entityManager.createQuery(
                        "SELECT l FROM LuotDangKy l " +
                                "JOIN FETCH l.benhNhan bn " +
                                "JOIN FETCH l.lichTruc lt " +
                                "JOIN FETCH lt.bacSi bs " +
                                "JOIN FETCH bs.chuyenKhoa ck " +
                                "WHERE l.maLuotDK = :maLuotDK",
                        LuotDangKy.class)
                .setParameter("maLuotDK", request.getMaLuotDK())
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new BusinessException("TURN_NOT_FOUND",
                        "Không tìm thấy lượt đăng ký khám mã " + request.getMaLuotDK() + "."));

        if (!turn.getLichTruc().getBacSi().getMaBacSi().equals(bacSi.getMaBacSi())) {
            throw new BusinessException("BR19_DOCTOR_MISMATCH",
                    "BR19: Bạn không có quyền lập hoặc chỉnh sửa phiếu khám của bác sĩ khác.");
        }
        if (!AppConstants.LUOT_DANG_KHAM.equals(turn.getTrangThai())
                && !AppConstants.LUOT_DA_KHAM.equals(turn.getTrangThai())) {
            throw new BusinessException("INVALID_TURN_STATE",
                    "Chỉ được lập phiếu khám khi bệnh nhân đang ở trạng thái 'Đang khám'.");
        }

        List<PrescriptionItemRequest> rawItems = request.isKhongCoDon()
                ? List.of()
                : (request.getChiTietDonThuoc() != null ? request.getChiTietDonThuoc() : List.of());

        boolean coDonThuoc = !rawItems.isEmpty();
        if (coDonThuoc) {
            validatePrescriptionItems(rawItems);
        }

        PhieuKham existing = entityManager.createQuery(
                        "SELECT p FROM PhieuKham p WHERE p.luotDangKy.maLuotDK = :maLuotDK",
                        PhieuKham.class)
                .setParameter("maLuotDK", turn.getMaLuotDK())
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);

        boolean isUpdate = existing != null;
        Map<String, Object> oldAuditSnapshot = null;

        if (isUpdate) {
            String currentStatus = existing.getTrangThaiDon();
            if (AppConstants.DON_DA_PHAT_THUOC.equals(currentStatus)
                    || AppConstants.DON_CHO_PHAT_THUOC.equals(currentStatus)) {
                throw new BusinessException("EXAM_ALREADY_LOCKED",
                        "Phiếu khám '" + existing.getMaPhieuKham() + "' đã thanh toán/chờ phát thuốc nên không thể chỉnh sửa.");
            }
            List<ChiTietDonThuoc> oldLines = findPrescriptionEntities(existing.getMaPhieuKham());
            oldAuditSnapshot = buildAuditSnapshot(existing, oldLines);
        }

        ChuyenKhoa chuyenKhoa = turn.getLichTruc().getBacSi().getChuyenKhoa();
        PhieuKham phieuKham = isUpdate ? existing : new PhieuKham();

        if (!isUpdate) {
            phieuKham.setMaPhieuKham(generateNextPhieuKhamCode());
            phieuKham.setLuotDangKy(turn);
            phieuKham.setBenhNhan(turn.getBenhNhan());
            phieuKham.setBacSi(bacSi);
            phieuKham.setChuyenKhoa(chuyenKhoa);
            phieuKham.setNgayGioKham(LocalDateTime.now());
            // BR08: Đóng băng đơn giá khám chuyên khoa tại thời điểm lập phiếu (DECIMAL(18,0))
            phieuKham.setDonGiaKhamTaiThoiDiem(
                    chuyenKhoa.getDonGiaKham().setScale(0, RoundingMode.HALF_UP));
        }

        phieuKham.setTrieuChung(request.getTrieuChung() != null ? request.getTrieuChung().trim() : "");
        phieuKham.setChanDoan(request.getChanDoan().trim());
        // Khớp chặt CHECK SQL: 'Không có đơn' hoặc 'Chờ thanh toán'
        phieuKham.setTrangThaiDon(coDonThuoc
                ? AppConstants.DON_CHO_THANH_TOAN
                : AppConstants.DON_KHONG_CO_DON);
        phieuKham.setLyDoBatThuong(null);

        phieuKham = phieuKhamRepository.saveAndFlush(phieuKham);

        if (isUpdate) {
            entityManager.createQuery("DELETE FROM ChiTietDonThuoc c WHERE c.phieuKham.maPhieuKham = :maPk")
                    .setParameter("maPk", phieuKham.getMaPhieuKham())
                    .executeUpdate();
            entityManager.flush();
        }

        List<ChiTietDonThuoc> savedLines = new ArrayList<>();
        if (coDonThuoc) {
            for (PrescriptionItemRequest item : rawItems) {
                Thuoc thuoc = thuocRepository.findById(item.getMaThuoc().trim())
                        .orElseThrow(() -> new BusinessException("MEDICINE_NOT_FOUND",
                                "Không tìm thấy thuốc mã '" + item.getMaThuoc() + "' trong danh mục."));

                if (!AppConstants.DM_DANG_SU_DUNG.equals(thuoc.getTrangThai())) {
                    throw new BusinessException("MEDICINE_DISCONTINUED",
                            "Thuốc '" + thuoc.getTenThuoc() + "' đã ngừng sử dụng, không được phép kê đơn.");
                }

                ChiTietDonThuoc line = ChiTietDonThuoc.builder()
                        .phieuKham(phieuKham)
                        .thuoc(thuoc)
                        .tongSoLuong(item.getTongSoLuong())
                        .lieuSang(normalizeDose(item.getLieuSang()))
                        .lieuTrua(normalizeDose(item.getLieuTrua()))
                        .lieuChieu(normalizeDose(item.getLieuChieu()))
                        .lieuToi(normalizeDose(item.getLieuToi()))
                        .thoiDiemUong(item.getThoiDiemUong().trim())
                        .donGiaTaiThoiDiem(thuoc.getDonGia().setScale(0, RoundingMode.HALF_UP))
                        .build();

                savedLines.add(chiTietDonThuocRepository.save(line));
            }
            chiTietDonThuocRepository.flush();
        }

        // BR20: Ghi Audit Log chuẩn CHECK SQL (NhatKyHeThong)
        TaiKhoanNhanVien actor = resolveDoctorStaffAccount(bacSi, maNhanVien);
        Map<String, Object> newAuditSnapshot = buildAuditSnapshot(phieuKham, savedLines);
        String note = isUpdate ? "Cập nhật phiếu khám trước khi thanh toán" : "Lập mới phiếu khám bệnh";

        clinicAuditHelper.record(
                actor,
                AppConstants.LOG_LAP_PHIEU_KHAM,
                AppConstants.OBJ_PHIEU_KHAM,
                phieuKham.getMaPhieuKham(),
                oldAuditSnapshot,
                newAuditSnapshot,
                note
        );

        if (coDonThuoc || (oldAuditSnapshot != null && Boolean.TRUE.equals(oldAuditSnapshot.get("coDonThuoc")))) {
            Object oldRx = oldAuditSnapshot != null ? oldAuditSnapshot.get("chiTietDonThuoc") : null;
            clinicAuditHelper.record(
                    actor,
                    AppConstants.LOG_KE_DON_THUOC,
                    AppConstants.OBJ_CHI_TIET_DON_THUOC,
                    phieuKham.getMaPhieuKham(),
                    oldRx,
                    newAuditSnapshot.get("chiTietDonThuoc"),
                    coDonThuoc ? "Kê đơn gồm " + savedLines.size() + " loại thuốc" : "Chuyển sang không có đơn thuốc"
            );
        }

        String maBacSi = bacSi.getMaBacSi();
        Integer maLichTruc = turn.getLichTruc().getMaLichTruc();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    queueRealtimeService.broadcastQueueUpdate(
                            maBacSi, maLichTruc, QueueRealtimePayload.EVENT_EXAM_SAVED);
                }
            });
        }

        return toBm4Dto(phieuKham, savedLines);
    }

    @Transactional(readOnly = true)
    public PhieuKhamBm4Dto getPhieuKhamBm4(String maPhieuKham) {
        PhieuKham pk = entityManager.createQuery(
                        "SELECT p FROM PhieuKham p " +
                                "JOIN FETCH p.benhNhan bn " +
                                "JOIN FETCH p.bacSi bs " +
                                "JOIN FETCH p.chuyenKhoa ck " +
                                "JOIN FETCH p.luotDangKy l " +
                                "JOIN FETCH l.lichTruc lt " +
                                "WHERE p.maPhieuKham = :maPk",
                        PhieuKham.class)
                .setParameter("maPk", maPhieuKham)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new BusinessException("EXAM_NOT_FOUND",
                        "Không tìm thấy phiếu khám bệnh mã '" + maPhieuKham + "'."));

        return toBm4Dto(pk, findPrescriptionEntities(pk.getMaPhieuKham()));
    }

    @Transactional(readOnly = true)
    public PhieuKhamBm4Dto findPhieuKhamByLuot(Integer maLuotDK) {
        List<PhieuKham> list = entityManager.createQuery(
                        "SELECT p FROM PhieuKham p " +
                                "JOIN FETCH p.benhNhan bn " +
                                "JOIN FETCH p.bacSi bs " +
                                "JOIN FETCH p.chuyenKhoa ck " +
                                "JOIN FETCH p.luotDangKy l " +
                                "JOIN FETCH l.lichTruc lt " +
                                "WHERE l.maLuotDK = :maLuotDK",
                        PhieuKham.class)
                .setParameter("maLuotDK", maLuotDK)
                .setMaxResults(1)
                .getResultList();
        if (list.isEmpty()) {
            return null;
        }
        PhieuKham pk = list.get(0);
        return toBm4Dto(pk, findPrescriptionEntities(pk.getMaPhieuKham()));
    }

    public void validatePrescriptionItems(List<PrescriptionItemRequest> items) {
        Set<String> seenMedicines = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
            PrescriptionItemRequest item = items.get(i);
            int rowNum = i + 1;

            if (item == null || item.getMaThuoc() == null || item.getMaThuoc().isBlank()) {
                throw new BusinessException("BR09_MEDICINE_REQUIRED",
                        "BR09 (Dòng " + rowNum + "): Vui lòng chọn tên thuốc trong danh mục.");
            }
            String code = item.getMaThuoc().trim().toUpperCase();
            if (!seenMedicines.add(code)) {
                throw new BusinessException("BR09_DUPLICATE_MEDICINE",
                        "BR09 (Dòng " + rowNum + "): Thuốc mã '" + code + "' bị trùng lặp trong cùng một đơn thuốc.");
            }

            if (item.getTongSoLuong() == null || item.getTongSoLuong() <= 0) {
                throw new BusinessException("BR09_INVALID_QUANTITY",
                        "BR09 (Dòng " + rowNum + "): Tổng số lượng thuốc phải là số nguyên dương lớn hơn 0.");
            }

            BigDecimal sang = validateSingleDose(item.getLieuSang(), "Sáng", rowNum);
            BigDecimal trua = validateSingleDose(item.getLieuTrua(), "Trưa", rowNum);
            BigDecimal chieu = validateSingleDose(item.getLieuChieu(), "Chiều", rowNum);
            BigDecimal toi = validateSingleDose(item.getLieuToi(), "Tối", rowNum);

            if (sang.add(trua).add(chieu).add(toi).compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("BR09_ZERO_DOSAGE",
                        "BR09 (Dòng " + rowNum + "): Tổng liều dùng 4 buổi phải lớn hơn 0.");
            }

            String timing = item.getThoiDiemUong() != null ? item.getThoiDiemUong().trim() : "";
            if (!AppConstants.UONG_TRUOC_AN.equals(timing) && !AppConstants.UONG_SAU_AN.equals(timing)) {
                throw new BusinessException("BR09_MEAL_TIMING_REQUIRED",
                        "BR09 (Dòng " + rowNum + "): Bắt buộc chọn 'Trước khi ăn' hoặc 'Sau khi ăn'.");
            }
        }
    }

    private BigDecimal validateSingleDose(BigDecimal rawDose, String sessionLabel, int rowNum) {
        BigDecimal dose = normalizeDose(rawDose);
        if (dose.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("BR09_NEGATIVE_DOSE",
                    "BR09 (Dòng " + rowNum + "): Liều buổi " + sessionLabel + " không được âm.");
        }
        if (dose.compareTo(MAX_SESSION_DOSE) > 0) {
            throw new BusinessException("BR09_DOSE_OVERFLOW",
                    "BR09 (Dòng " + rowNum + "): Liều buổi " + sessionLabel + " vượt ngưỡng cho phép.");
        }
        if (dose.remainder(DOSE_STEP).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException("BR09_INVALID_HALF_STEP",
                    "BR09 (Dòng " + rowNum + "): Liều buổi " + sessionLabel
                            + " chỉ chấp nhận bước lẻ 0.5 (ví dụ: 0, 0.5, 1, 1.5, 2).");
        }
        return dose;
    }

    private BigDecimal normalizeDose(BigDecimal dose) {
        return (dose == null ? BigDecimal.ZERO : dose).setScale(1, RoundingMode.HALF_UP);
    }

    private List<ChiTietDonThuoc> findPrescriptionEntities(String maPhieuKham) {
        return entityManager.createQuery(
                        "SELECT c FROM ChiTietDonThuoc c JOIN FETCH c.thuoc " +
                                "WHERE c.phieuKham.maPhieuKham = :maPk " +
                                "ORDER BY c.maCTDonThuoc ASC",
                        ChiTietDonThuoc.class)
                .setParameter("maPk", maPhieuKham)
                .getResultList();
    }

    private TaiKhoanNhanVien resolveDoctorStaffAccount(BacSi bacSi, String maNhanVien) {
        if (maNhanVien != null && !maNhanVien.isBlank()) {
            var opt = taiKhoanNhanVienRepository.findById(maNhanVien);
            if (opt.isPresent()) {
                return opt.get();
            }
        }
        return bacSi.getTaiKhoan();
    }

    private String generateNextPhieuKhamCode() {
        String prefix = "PK-" + LocalDate.now().format(CODE_DATE_FMT) + "-";
        Long count = entityManager.createQuery(
                        "SELECT COUNT(p) FROM PhieuKham p WHERE p.maPhieuKham LIKE :prefix",
                        Long.class)
                .setParameter("prefix", prefix + "%")
                .getSingleResult();
        long seq = (count != null ? count : 0L) + 1;
        String candidate = String.format("%s%03d", prefix, seq);
        while (phieuKhamRepository.existsById(candidate)) {
            seq++;
            candidate = String.format("%s%03d", prefix, seq);
        }
        return candidate;
    }

    private Map<String, Object> buildAuditSnapshot(PhieuKham pk, List<ChiTietDonThuoc> lines) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("maPhieuKham", pk.getMaPhieuKham());
        snap.put("maLuotDK", pk.getLuotDangKy() != null ? pk.getLuotDangKy().getMaLuotDK() : null);
        snap.put("maBenhNhan", pk.getBenhNhan() != null ? pk.getBenhNhan().getMaBenhNhan() : null);
        snap.put("maBacSi", pk.getBacSi() != null ? pk.getBacSi().getMaBacSi() : null);
        snap.put("maChuyenKhoa", pk.getChuyenKhoa() != null ? pk.getChuyenKhoa().getMaChuyenKhoa() : null);
        snap.put("trieuChung", pk.getTrieuChung());
        snap.put("chanDoan", pk.getChanDoan());
        snap.put("donGiaKhamTaiThoiDiem", pk.getDonGiaKhamTaiThoiDiem());
        snap.put("coDonThuoc", !AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon()));
        snap.put("trangThaiDon", pk.getTrangThaiDon());

        List<Map<String, Object>> rxList = new ArrayList<>();
        for (ChiTietDonThuoc line : lines) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("maThuoc", line.getThuoc().getMaThuoc());
            item.put("tenThuoc", line.getThuoc().getTenThuoc());
            item.put("tongSoLuong", line.getTongSoLuong());
            item.put("lieuSang", line.getLieuSang());
            item.put("lieuTrua", line.getLieuTrua());
            item.put("lieuChieu", line.getLieuChieu());
            item.put("lieuToi", line.getLieuToi());
            item.put("thoiDiemUong", line.getThoiDiemUong());
            item.put("donGiaTaiThoiDiem", line.getDonGiaTaiThoiDiem());
            rxList.add(item);
        }
        snap.put("chiTietDonThuoc", rxList);
        return snap;
    }

    public PhieuKhamBm4Dto toBm4Dto(PhieuKham pk, List<ChiTietDonThuoc> lines) {
        BenhNhan bn = pk.getBenhNhan();
        TheBaoHiem the = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t JOIN FETCH t.loaiBaoHiem " +
                                "WHERE t.benhNhan.maBenhNhan = :maBn",
                        TheBaoHiem.class)
                .setParameter("maBn", bn.getMaBenhNhan())
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);

        String phong = (pk.getLuotDangKy() != null && pk.getLuotDangKy().getLichTruc() != null)
                ? pk.getLuotDangKy().getLichTruc().getMaPhongKham()
                : pk.getBacSi().getPhongMacDinh();

        List<PhieuKhamBm4Dto.PrescriptionLineDto> rxDtos = new ArrayList<>();
        int idx = 1;
        for (ChiTietDonThuoc line : lines) {
            rxDtos.add(PhieuKhamBm4Dto.PrescriptionLineDto.builder()
                    .stt(idx++)
                    .maThuoc(line.getThuoc().getMaThuoc())
                    .tenThuoc(line.getThuoc().getTenThuoc())
                    .donViTinh(line.getThuoc().getDonViTinh())
                    .tongSoLuong(line.getTongSoLuong())
                    .lieuSang(line.getLieuSang())
                    .lieuTrua(line.getLieuTrua())
                    .lieuChieu(line.getLieuChieu())
                    .lieuToi(line.getLieuToi())
                    .thoiDiemUong(line.getThoiDiemUong())
                    .donGiaTaiThoiDiem(line.getDonGiaTaiThoiDiem())
                    .build());
        }

        boolean coDon = !AppConstants.DON_KHONG_CO_DON.equals(pk.getTrangThaiDon()) && !rxDtos.isEmpty();

        return PhieuKhamBm4Dto.builder()
                .maPhieuKham(pk.getMaPhieuKham())
                .maLuotDK(pk.getLuotDangKy() != null ? pk.getLuotDangKy().getMaLuotDK() : null)
                .ngayGioKham(pk.getNgayGioKham())
                .maBenhNhan(bn.getMaBenhNhan())
                .hoTenBenhNhan(bn.getHoTen())
                .maTheTu(the != null ? the.getMaTheTu() : "--")
                .gioiTinh(bn.getGioiTinh())
                .tuoi(greetingHelper.calculateExactAge(bn.getNgaySinh(), LocalDate.now()))
                .tenLoaiBH(the != null && the.getLoaiBaoHiem() != null ? the.getLoaiBaoHiem().getTenLoaiBH() : "Không BH")
                .maChuyenKhoa(pk.getChuyenKhoa().getMaChuyenKhoa())
                .tenChuyenKhoa(pk.getChuyenKhoa().getTenChuyenKhoa())
                .maBacSi(pk.getBacSi().getMaBacSi())
                .trinhDoBacSi(pk.getBacSi().getTrinhDo())
                .tenBacSi(pk.getBacSi().getHoTen())
                .maPhongKham(phong)
                .trieuChung(pk.getTrieuChung())
                .chanDoan(pk.getChanDoan())
                .donGiaKhamTaiThoiDiem(pk.getDonGiaKhamTaiThoiDiem())
                .coDonThuoc(coDon)
                .trangThaiDon(pk.getTrangThaiDon())
                .chiTietDonThuoc(rxDtos)
                .build();
    }
}
