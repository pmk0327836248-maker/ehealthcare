package com.ehealthcare.ehealthcare.service.patient;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.patient.HealthRecordFormDto;
import com.ehealthcare.ehealthcare.dto.patient.HealthRecordItemDto;
import com.ehealthcare.ehealthcare.dto.patient.PatientCardFormDto;
import com.ehealthcare.ehealthcare.dto.patient.PatientSummaryDto;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.HoSoSucKhoe;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.repository.BenhNhanRepository;
import com.ehealthcare.ehealthcare.repository.HoSoSucKhoeRepository;
import com.ehealthcare.ehealthcare.repository.LoaiBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.repository.TheBaoHiemRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Dịch vụ nghiệp vụ Quản lý Hồ sơ Bệnh nhân, Cấp thẻ BH (UC01 - M09a)
 * và Cập nhật Hồ sơ Sức khỏe định kỳ hằng năm (UC02 - M09b).
 * (Thành viên 1 phụ trách — khớp 100% lược đồ SQL Server V1__init_schema.sql).
 */
@Service
@RequiredArgsConstructor
public class PatientProfileService {

    private static final Pattern VN_PHONE_PATTERN = Pattern.compile("^0[0-9]{9,10}$");
    private static final Set<String> VALID_BLOOD_TYPES = Set.of("A", "B", "AB", "O");
    private static final Set<String> VALID_RH_FACTORS = Set.of("Rh+", "Rh-");

    public static final BigDecimal MIN_HEIGHT_CM = new BigDecimal("30.00");
    public static final BigDecimal MAX_HEIGHT_CM = new BigDecimal("250.00");
    public static final BigDecimal MIN_WEIGHT_KG = new BigDecimal("2.00");
    public static final BigDecimal MAX_WEIGHT_KG = new BigDecimal("300.00");
    public static final int MIN_HEART_RATE = 30;
    public static final int MAX_HEART_RATE = 250;

    @PersistenceContext
    private EntityManager entityManager;

    private final BenhNhanRepository benhNhanRepository;
    private final TheBaoHiemRepository theBaoHiemRepository;
    private final LoaiBaoHiemRepository loaiBaoHiemRepository;
    private final HoSoSucKhoeRepository hoSoSucKhoeRepository;
    private final TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;

    @Transactional(readOnly = true)
    public List<PatientSummaryDto> searchPatients(String keyword) {
        String cleanKeyword = keyword == null ? "" : keyword.trim();

        String jpql = "SELECT t FROM TheBaoHiem t " +
                "JOIN FETCH t.benhNhan b " +
                "JOIN FETCH t.loaiBaoHiem l " +
                (cleanKeyword.isEmpty()
                        ? ""
                        : "WHERE LOWER(t.maTheTu) LIKE :kw " +
                          "OR LOWER(b.hoTen) LIKE :kw " +
                          "OR LOWER(b.maBenhNhan) LIKE :kw " +
                          "OR b.sdtBenhNhan LIKE :kw " +
                          "OR b.sdtNguoiNha LIKE :kw ") +
                "ORDER BY b.maBenhNhan DESC";

        var query = entityManager.createQuery(jpql, TheBaoHiem.class);
        if (!cleanKeyword.isEmpty()) {
            query.setParameter("kw", "%" + cleanKeyword.toLowerCase() + "%");
        }
        return query.getResultList().stream().map(this::toSummaryDto).toList();
    }

    @Transactional(readOnly = true)
    public List<LoaiBaoHiem> getAllInsurancePackages() {
        return entityManager.createQuery(
                        "SELECT l FROM LoaiBaoHiem l ORDER BY l.maLoaiBH ASC", LoaiBaoHiem.class)
                .getResultList();
    }

    @Transactional(readOnly = true)
    public PatientCardFormDto getPatientCardForm(String maBenhNhan) {
        TheBaoHiem the = findCardByPatientId(maBenhNhan);
        BenhNhan bn = the.getBenhNhan();
        HoSoSucKhoe latestBm2 = findLatestHealthRecordEntity(maBenhNhan);

        PatientCardFormDto dto = new PatientCardFormDto();
        dto.setMaBenhNhan(bn.getMaBenhNhan());
        dto.setMaTheTu(the.getMaTheTu());
        dto.setHoTen(bn.getHoTen());
        dto.setNgaySinh(bn.getNgaySinh());
        dto.setGioiTinh(bn.getGioiTinh());
        dto.setDiaChi(bn.getDiaChi());
        dto.setSdtBenhNhan(bn.getSdtBenhNhan());
        dto.setSdtNguoiNha(bn.getSdtNguoiNha());

        dto.setMaLoaiBH(the.getLoaiBaoHiem().getMaLoaiBH());
        dto.setNgayCap(the.getNgayCap());
        dto.setNgayHetHan(the.getNgayHetHan());
        dto.setTrangThaiThe(the.getTrangThai());

        dto.setNhomMau(bn.getNhomMau());
        dto.setYeuToRh(bn.getYeuToRh());
        if (latestBm2 != null) {
            dto.setCanNang(latestBm2.getCanNang());
            dto.setChieuCao(latestBm2.getChieuCao());
            dto.setNhipTim(latestBm2.getNhipTim());
        }
        return dto;
    }

    /**
     * UC01 (M09a):
     * - Tạo mới: Transaction lưu đồng thời 3 bảng ({@code BenhNhan}, {@code TheBaoHiem}, {@code HoSoSucKhoe}).
     * - Cập nhật: Cập nhật hành chính &amp; chuyển đổi gói bảo hiểm (khóa cứng Nhóm máu / Rh theo BR16).
     */
    @Transactional
    public PatientSummaryDto savePatientAndCard(PatientCardFormDto form, String maNhanVien) {
        validateBasicPatientInfo(form);

        LoaiBaoHiem loaiBH = loaiBaoHiemRepository.findById(form.getMaLoaiBH())
                .orElseThrow(() -> new BusinessException("INVALID_INSURANCE",
                        "Loại bảo hiểm được chọn không tồn tại trong hệ thống."));

        LocalDate ngayCap = form.getNgayCap() != null ? form.getNgayCap() : LocalDate.now();
        LocalDate ngayHetHan = form.getNgayHetHan();
        if (ngayHetHan == null) {
            ngayHetHan = AppConstants.MA_BH_KHONG_BAO_HIEM.equalsIgnoreCase(loaiBH.getMaLoaiBH())
                    ? ngayCap.plusYears(10)
                    : ngayCap.plusYears(1);
        }
        if (ngayHetHan.isBefore(ngayCap)) {
            throw new BusinessException("INVALID_CARD_DATES",
                    "Ngày hết hạn thẻ bảo hiểm không được trước ngày cấp thẻ.");
        }

        String trangThaiThe = (form.getTrangThaiThe() == null || form.getTrangThaiThe().isBlank())
                ? AppConstants.THE_DANG_HIEU_LUC
                : form.getTrangThaiThe().trim();

        boolean isCreate = form.getMaBenhNhan() == null || form.getMaBenhNhan().isBlank();
        if (isCreate) {
            return createNewPatientTransaction(form, loaiBH, ngayCap, ngayHetHan, trangThaiThe, maNhanVien);
        }
        return updateExistingPatientAndPackage(form, loaiBH, ngayCap, ngayHetHan, trangThaiThe);
    }

    private PatientSummaryDto createNewPatientTransaction(
            PatientCardFormDto form,
            LoaiBaoHiem loaiBH,
            LocalDate ngayCap,
            LocalDate ngayHetHan,
            String trangThaiThe,
            String maNhanVien) {

        validateBloodAndRh(form.getNhomMau(), form.getYeuToRh());
        validatePhysiologicalMetrics(form.getChieuCao(), form.getCanNang(), form.getNhipTim());

        TaiKhoanNhanVien nhanVien = resolveStaffAccount(maNhanVien);

        String maTheTu = (form.getMaTheTu() == null || form.getMaTheTu().isBlank())
                ? generateNextCardId()
                : form.getMaTheTu().trim().toUpperCase();

        if (theBaoHiemRepository.existsById(maTheTu)) {
            throw new BusinessException("DUPLICATE_CARD_ID",
                    "Mã thẻ bảo hiểm từ '" + maTheTu + "' đã tồn tại. Vui lòng nhập mã khác hoặc để trống để tự sinh.");
        }

        String maBenhNhan = generateNextPatientId();
        String diaChi = (form.getDiaChi() == null || form.getDiaChi().isBlank())
                ? "Chưa cập nhật"
                : form.getDiaChi().trim();

        // 1. Lưu bảng BenhNhan
        BenhNhan bn = BenhNhan.builder()
                .maBenhNhan(maBenhNhan)
                .hoTen(form.getHoTen().trim())
                .ngaySinh(form.getNgaySinh())
                .gioiTinh(form.getGioiTinh().trim())
                .diaChi(diaChi)
                .sdtBenhNhan(form.getSdtBenhNhan().trim())
                .sdtNguoiNha(form.getSdtNguoiNha().trim())
                .nhomMau(form.getNhomMau().trim())
                .yeuToRh(form.getYeuToRh().trim())
                .build();
        benhNhanRepository.save(bn);

        // 2. Lưu bảng TheBaoHiem
        TheBaoHiem the = TheBaoHiem.builder()
                .maTheTu(maTheTu)
                .benhNhan(bn)
                .loaiBaoHiem(loaiBH)
                .ngayCap(ngayCap)
                .ngayHetHan(ngayHetHan)
                .trangThai(trangThaiThe)
                .build();
        theBaoHiemRepository.save(the);

        // 3. Lưu bảng HoSoSucKhoe ban đầu (BM2 - FR05)
        HoSoSucKhoe bm2 = HoSoSucKhoe.builder()
                .benhNhan(bn)
                .namCapNhat(LocalDate.now().getYear())
                .ngayDo(LocalDate.now())
                .chieuCao(form.getChieuCao().setScale(2, RoundingMode.HALF_UP))
                .canNang(form.getCanNang().setScale(2, RoundingMode.HALF_UP))
                .nhipTim(form.getNhipTim())
                .ghiChu("Khám sức khỏe tổng quát ban đầu (BM2)")
                .nhanVien(nhanVien)
                .build();
        hoSoSucKhoeRepository.save(bm2);

        return toSummaryDto(the);
    }

    private PatientSummaryDto updateExistingPatientAndPackage(
            PatientCardFormDto form,
            LoaiBaoHiem loaiBH,
            LocalDate ngayCap,
            LocalDate ngayHetHan,
            String trangThaiThe) {

        TheBaoHiem the = findCardByPatientId(form.getMaBenhNhan());
        BenhNhan bn = the.getBenhNhan();

        // Giữ nguyên Nhóm máu & Yếu tố Rh (BR16)
        bn.setHoTen(form.getHoTen().trim());
        bn.setNgaySinh(form.getNgaySinh());
        bn.setGioiTinh(form.getGioiTinh().trim());
        bn.setDiaChi((form.getDiaChi() == null || form.getDiaChi().isBlank())
                ? bn.getDiaChi() : form.getDiaChi().trim());
        bn.setSdtBenhNhan(form.getSdtBenhNhan().trim());
        bn.setSdtNguoiNha(form.getSdtNguoiNha().trim());
        benhNhanRepository.save(bn);

        // Chuyển đổi gói bảo hiểm / gia hạn thẻ (UC01 Alt 3a)
        the.setLoaiBaoHiem(loaiBH);
        the.setNgayCap(ngayCap);
        the.setNgayHetHan(ngayHetHan);
        the.setTrangThai(trangThaiThe);
        theBaoHiemRepository.save(the);

        return toSummaryDto(the);
    }

    @Transactional(readOnly = true)
    public PatientSummaryDto getPatientSummaryById(String maBenhNhan) {
        return toSummaryDto(findCardByPatientId(maBenhNhan));
    }

    @Transactional(readOnly = true)
    public PatientSummaryDto findSinglePatientForBm2(String keyword) {
        List<PatientSummaryDto> matches = searchPatients(keyword);
        if (matches.isEmpty()) {
            throw new BusinessException("PATIENT_NOT_FOUND",
                    "Không tìm thấy hồ sơ bệnh nhân hoặc mã thẻ bảo hiểm '" + keyword + "'.");
        }
        return matches.get(0);
    }

    @Transactional(readOnly = true)
    public List<HealthRecordItemDto> getHealthRecordHistory(String maBenhNhan) {
        List<HoSoSucKhoe> records = entityManager.createQuery(
                        "SELECT h FROM HoSoSucKhoe h " +
                                "JOIN FETCH h.nhanVien nv " +
                                "WHERE h.benhNhan.maBenhNhan = :maBenhNhan " +
                                "ORDER BY h.namCapNhat ASC, h.ngayDo ASC, h.maHoSoSK ASC",
                        HoSoSucKhoe.class)
                .setParameter("maBenhNhan", maBenhNhan)
                .getResultList();

        return records.stream().map(this::toHealthItemDto).toList();
    }

    /**
     * UC02 (M09b): Thêm bản ghi chỉ số sức khỏe định kỳ năm mới (không ghi đè năm cũ - FR06, khóa Nhóm máu/Rh - BR16).
     */
    @Transactional
    public HealthRecordItemDto addAnnualHealthRecord(HealthRecordFormDto form, String maNhanVien) {
        if (form.getMaBenhNhan() == null || form.getMaBenhNhan().isBlank()) {
            throw new BusinessException("PATIENT_REQUIRED", "Vui lòng chọn bệnh nhân trước khi cập nhật chỉ số sức khỏe.");
        }

        BenhNhan bn = benhNhanRepository.findById(form.getMaBenhNhan())
                .orElseThrow(() -> new BusinessException("PATIENT_NOT_FOUND",
                        "Không tìm thấy hồ sơ bệnh nhân mã " + form.getMaBenhNhan() + "."));

        validatePhysiologicalMetrics(form.getChieuCao(), form.getCanNang(), form.getNhipTim());

        LocalDate ngayDo = form.getNgayDo() != null ? form.getNgayDo() : LocalDate.now();
        int namCapNhat = form.getNamCapNhat() != null ? form.getNamCapNhat() : ngayDo.getYear();
        int currentYear = LocalDate.now().getYear();

        if (bn.getNgaySinh() != null && namCapNhat < bn.getNgaySinh().getYear()) {
            throw new BusinessException("INVALID_YEAR",
                    "Năm khám (" + namCapNhat + ") không thể nhỏ hơn năm sinh của bệnh nhân.");
        }
        if (namCapNhat > currentYear + 1) {
            throw new BusinessException("INVALID_YEAR",
                    "Năm khám (" + namCapNhat + ") không hợp lệ so với thời điểm hiện tại.");
        }

        // Chặn ghi đè năm cũ (BR16, FR06)
        Long existedPastYear = entityManager.createQuery(
                        "SELECT COUNT(h) FROM HoSoSucKhoe h " +
                                "WHERE h.benhNhan.maBenhNhan = :maBenhNhan AND h.namCapNhat = :nam AND :nam < :currentYear",
                        Long.class)
                .setParameter("maBenhNhan", bn.getMaBenhNhan())
                .setParameter("nam", namCapNhat)
                .setParameter("currentYear", currentYear)
                .getSingleResult();
        if (existedPastYear != null && existedPastYear > 0) {
            throw new BusinessException("PAST_YEAR_LOCKED",
                    "Dữ liệu sức khỏe năm cũ (" + namCapNhat + ") đã được khóa lưu trữ, không được ghi đè theo BR16.");
        }

        // Tùy chọn cập nhật địa chỉ / SĐT (UC02 Alt 3b)
        if (form.isCapNhatLienHe()) {
            validatePhonePair(form.getSdtBenhNhan(), form.getSdtNguoiNha());
            if (form.getDiaChi() != null && !form.getDiaChi().isBlank()) {
                bn.setDiaChi(form.getDiaChi().trim());
            }
            bn.setSdtBenhNhan(form.getSdtBenhNhan().trim());
            bn.setSdtNguoiNha(form.getSdtNguoiNha().trim());
            benhNhanRepository.save(bn);
        }

        TaiKhoanNhanVien nhanVien = resolveStaffAccount(maNhanVien);
        String ghiChu = (form.getGhiChu() == null || form.getGhiChu().isBlank())
                ? "Định kỳ năm " + namCapNhat
                : form.getGhiChu().trim();

        HoSoSucKhoe record = HoSoSucKhoe.builder()
                .benhNhan(bn)
                .namCapNhat(namCapNhat)
                .ngayDo(ngayDo)
                .chieuCao(form.getChieuCao().setScale(2, RoundingMode.HALF_UP))
                .canNang(form.getCanNang().setScale(2, RoundingMode.HALF_UP))
                .nhipTim(form.getNhipTim())
                .ghiChu(ghiChu)
                .nhanVien(nhanVien)
                .build();

        hoSoSucKhoeRepository.save(record);
        return toHealthItemDto(record);
    }

    public void validatePhysiologicalMetrics(BigDecimal chieuCao, BigDecimal canNang, Integer nhipTim) {
        if (chieuCao == null || chieuCao.compareTo(MIN_HEIGHT_CM) < 0 || chieuCao.compareTo(MAX_HEIGHT_CM) > 0) {
            throw new BusinessException("INVALID_HEIGHT",
                    "Chiều cao phải nằm trong ngưỡng sinh lý hợp lệ từ 30 đến 250 cm.");
        }
        if (canNang == null || canNang.compareTo(MIN_WEIGHT_KG) < 0 || canNang.compareTo(MAX_WEIGHT_KG) > 0) {
            throw new BusinessException("INVALID_WEIGHT",
                    "Cân nặng phải nằm trong ngưỡng sinh lý hợp lệ từ 2 đến 300 kg.");
        }
        if (nhipTim == null || nhipTim < MIN_HEART_RATE || nhipTim > MAX_HEART_RATE) {
            throw new BusinessException("INVALID_HEART_RATE",
                    "Nhịp tim phải nằm trong ngưỡng sinh lý hợp lệ từ 30 đến 250 lần/phút.");
        }
    }

    public void validatePhonePair(String sdtBenhNhan, String sdtNguoiNha) {
        if (sdtBenhNhan == null || sdtBenhNhan.isBlank()) {
            throw new BusinessException("BR01_PHONE_REQUIRED", "BR01: Bắt buộc nhập Số điện thoại bệnh nhân.");
        }
        if (sdtNguoiNha == null || sdtNguoiNha.isBlank()) {
            throw new BusinessException("BR01_RELATIVE_PHONE_REQUIRED", "BR01: Bắt buộc nhập Số điện thoại liên hệ người nhà.");
        }
        if (!VN_PHONE_PATTERN.matcher(sdtBenhNhan.trim()).matches()) {
            throw new BusinessException("INVALID_PATIENT_PHONE",
                    "Số điện thoại bệnh nhân không hợp lệ (10–11 chữ số bắt đầu bằng 0).");
        }
        if (!VN_PHONE_PATTERN.matcher(sdtNguoiNha.trim()).matches()) {
            throw new BusinessException("INVALID_RELATIVE_PHONE",
                    "Số điện thoại người nhà không hợp lệ (10–11 chữ số bắt đầu bằng 0).");
        }
    }

    private void validateBasicPatientInfo(PatientCardFormDto form) {
        if (form.getHoTen() == null || form.getHoTen().isBlank()) {
            throw new BusinessException("NAME_REQUIRED", "Vui lòng nhập Họ và tên bệnh nhân.");
        }
        if (form.getNgaySinh() == null) {
            throw new BusinessException("DOB_REQUIRED", "Vui lòng nhập Ngày sinh bệnh nhân.");
        }
        LocalDate today = LocalDate.now();
        if (form.getNgaySinh().isAfter(today) || form.getNgaySinh().isBefore(today.minusYears(150))) {
            throw new BusinessException("INVALID_DOB", "Ngày sinh không hợp lệ.");
        }
        if (form.getGioiTinh() == null || (!"Nam".equals(form.getGioiTinh()) && !"Nữ".equals(form.getGioiTinh()))) {
            throw new BusinessException("GENDER_REQUIRED", "Vui lòng chọn Giới tính hợp lệ (Nam / Nữ).");
        }
        if (form.getMaLoaiBH() == null || form.getMaLoaiBH().isBlank()) {
            throw new BusinessException("INSURANCE_REQUIRED", "Vui lòng chọn Hình thức bảo hiểm.");
        }
        validatePhonePair(form.getSdtBenhNhan(), form.getSdtNguoiNha());
    }

    private void validateBloodAndRh(String nhomMau, String yeuToRh) {
        if (nhomMau == null || !VALID_BLOOD_TYPES.contains(nhomMau.trim())) {
            throw new BusinessException("INVALID_BLOOD_TYPE", "Vui lòng chọn Nhóm máu hợp lệ (A, B, AB hoặc O).");
        }
        if (yeuToRh == null || !VALID_RH_FACTORS.contains(yeuToRh.trim())) {
            throw new BusinessException("INVALID_RH", "Vui lòng chọn Yếu tố Rh hợp lệ (Rh+ hoặc Rh-).");
        }
    }

    private TaiKhoanNhanVien resolveStaffAccount(String maNhanVien) {
        if (maNhanVien != null && !maNhanVien.isBlank()) {
            var opt = taiKhoanNhanVienRepository.findById(maNhanVien);
            if (opt.isPresent()) {
                return opt.get();
            }
        }
        return entityManager.createQuery(
                        "SELECT t FROM TaiKhoanNhanVien t WHERE t.vaiTro = :role ORDER BY t.maNhanVien ASC",
                        TaiKhoanNhanVien.class)
                .setParameter("role", AppConstants.ROLE_ADMIN)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new BusinessException("STAFF_NOT_FOUND",
                        "Không xác định được tài khoản nhân viên thực hiện cập nhật hồ sơ."));
    }

    private TheBaoHiem findCardByPatientId(String maBenhNhan) {
        List<TheBaoHiem> list = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t " +
                                "JOIN FETCH t.benhNhan b " +
                                "JOIN FETCH t.loaiBaoHiem l " +
                                "WHERE b.maBenhNhan = :maBenhNhan",
                        TheBaoHiem.class)
                .setParameter("maBenhNhan", maBenhNhan)
                .setMaxResults(1)
                .getResultList();
        if (list.isEmpty()) {
            throw new BusinessException("PATIENT_NOT_FOUND",
                    "Không tìm thấy hồ sơ và thẻ bảo hiểm cho bệnh nhân mã " + maBenhNhan + ".");
        }
        return list.get(0);
    }

    private HoSoSucKhoe findLatestHealthRecordEntity(String maBenhNhan) {
        List<HoSoSucKhoe> list = entityManager.createQuery(
                        "SELECT h FROM HoSoSucKhoe h " +
                                "WHERE h.benhNhan.maBenhNhan = :maBenhNhan " +
                                "ORDER BY h.namCapNhat DESC, h.ngayDo DESC, h.maHoSoSK DESC",
                        HoSoSucKhoe.class)
                .setParameter("maBenhNhan", maBenhNhan)
                .setMaxResults(1)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    private String generateNextPatientId() {
        long count = benhNhanRepository.count() + 1;
        String candidate = String.format("BN%05d", count);
        while (benhNhanRepository.existsById(candidate)) {
            count++;
            candidate = String.format("BN%05d", count);
        }
        return candidate;
    }

    private String generateNextCardId() {
        int year = LocalDate.now().getYear();
        String prefix = "BH-" + year + "-";
        Long count = entityManager.createQuery(
                        "SELECT COUNT(t) FROM TheBaoHiem t WHERE t.maTheTu LIKE :prefix",
                        Long.class)
                .setParameter("prefix", prefix + "%")
                .getSingleResult();
        long seq = (count != null ? count : 0L) + 1;
        String candidate = String.format("%s%05d", prefix, seq);
        while (theBaoHiemRepository.existsById(candidate)) {
            seq++;
            candidate = String.format("%s%05d", prefix, seq);
        }
        return candidate;
    }

    private PatientSummaryDto toSummaryDto(TheBaoHiem the) {
        BenhNhan bn = the.getBenhNhan();
        LoaiBaoHiem loai = the.getLoaiBaoHiem();
        return PatientSummaryDto.builder()
                .maBenhNhan(bn.getMaBenhNhan())
                .maTheTu(the.getMaTheTu())
                .hoTen(bn.getHoTen())
                .ngaySinh(bn.getNgaySinh())
                .gioiTinh(bn.getGioiTinh())
                .diaChi(bn.getDiaChi())
                .sdtBenhNhan(bn.getSdtBenhNhan())
                .sdtNguoiNha(bn.getSdtNguoiNha())
                .maLoaiBH(loai.getMaLoaiBH())
                .tenLoaiBH(loai.getTenLoaiBH())
                .ngayCap(the.getNgayCap())
                .ngayHetHan(the.getNgayHetHan())
                .trangThaiThe(the.getTrangThai())
                .nhomMau(bn.getNhomMau())
                .yeuToRh(bn.getYeuToRh())
                .build();
    }

    private HealthRecordItemDto toHealthItemDto(HoSoSucKhoe h) {
        return HealthRecordItemDto.builder()
                .maHoSoSK(h.getMaHoSoSK())
                .namCapNhat(h.getNamCapNhat())
                .ngayDo(h.getNgayDo())
                .chieuCao(h.getChieuCao())
                .canNang(h.getCanNang())
                .nhipTim(h.getNhipTim())
                .ghiChu(h.getGhiChu())
                .nguoiCapNhat(h.getNhanVien() != null ? h.getNhanVien().getHoTen() : "--")
                .build();
    }
}
