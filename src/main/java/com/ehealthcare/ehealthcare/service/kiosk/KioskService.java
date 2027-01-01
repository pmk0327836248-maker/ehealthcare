package com.ehealthcare.ehealthcare.service.kiosk;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskDoctorQueueDto;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskPatientSessionDto;
import com.ehealthcare.ehealthcare.dto.kiosk.KioskSpecialtyDto;
import com.ehealthcare.ehealthcare.dto.kiosk.QueueTicketBm3Dto;
import com.ehealthcare.ehealthcare.dto.realtime.QueueRealtimePayload;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.CaTruc;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.LichTruc;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.LuotDangKy;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.repository.CaTrucRepository;
import com.ehealthcare.ehealthcare.repository.ChuyenKhoaRepository;
import com.ehealthcare.ehealthcare.service.realtime.QueueRealtimeService;
import com.ehealthcare.ehealthcare.util.ShiftUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Types;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Dịch vụ nghiệp vụ Phân hệ Kiosk tự phục vụ (PKG02: UC06, UC07, UC08, BM3).
 * (Thành viên 1 phụ trách — gọi trực tiếp Stored Procedure {@code sp_CapSoThuTu} trong V3__stored_procedures.sql).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KioskService {

    private static final DateTimeFormatter DATE_VN_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @PersistenceContext
    private EntityManager entityManager;

    private final CaTrucRepository caTrucRepository;
    private final ChuyenKhoaRepository chuyenKhoaRepository;
    private final com.ehealthcare.ehealthcare.util.ShiftUtils shiftUtils;
    private final KioskGreetingHelper greetingHelper;
    private final QueueRealtimeService queueRealtimeService;
    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    @Value("${ehealthcare.queue.use-stored-proc:auto}")
    private String useStoredProcMode;

    @Transactional(readOnly = true)
    public Optional<com.ehealthcare.ehealthcare.util.ShiftUtils.ActiveShift> getCurrentActiveShift() {
        List<CaTruc> allShifts = caTrucRepository.findAll();
        return shiftUtils.resolveCurrentShift(allShifts);
    }

    /**
     * UC06 (Flowchart 1): Quét thẻ bảo hiểm từ, kiểm tra đồng thời 3 điều kiện
     * (Tồn tại thẻ + TrangThai = 'Đang hiệu lực' + NgayHetHan >= NgayHienTai)
     * và tạo lời chào theo QĐ3 / BR17.
     */
    @Transactional(readOnly = true)
    public KioskPatientSessionDto scanAndIdentifyCard(String rawCardInput) {
        String maTheTu = sanitizeMagneticCardInput(rawCardInput);
        if (maTheTu.isEmpty()) {
            throw new BusinessException("CARD_EMPTY",
                    "Không đọc được mã thẻ bảo hiểm từ. Vui lòng đặt lại thẻ hoặc liên hệ quầy tiếp nhận.");
        }

        List<TheBaoHiem> cards = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t " +
                                "JOIN FETCH t.benhNhan b " +
                                "JOIN FETCH t.loaiBaoHiem l " +
                                "WHERE UPPER(t.maTheTu) = :maTheTu",
                        TheBaoHiem.class)
                .setParameter("maTheTu", maTheTu.toUpperCase())
                .setMaxResults(1)
                .getResultList();

        if (cards.isEmpty()) {
            throw new BusinessException("CARD_NOT_FOUND",
                    "Mã thẻ '" + maTheTu + "' không tồn tại trong hệ thống. Vui lòng liên hệ quầy tiếp nhận để được hỗ trợ.");
        }

        TheBaoHiem the = cards.get(0);
        BenhNhan bn = the.getBenhNhan();
        LoaiBaoHiem loai = the.getLoaiBaoHiem();
        LocalDate today = LocalDate.now();

        if (!AppConstants.THE_DANG_HIEU_LUC.equalsIgnoreCase(the.getTrangThai())) {
            throw new BusinessException("CARD_INACTIVE",
                    "Thẻ bảo hiểm '" + the.getMaTheTu() + "' hiện ở trạng thái '" + the.getTrangThai()
                            + "'. Vui lòng liên hệ quầy tiếp nhận.");
        }

        if (the.getNgayHetHan() == null || the.getNgayHetHan().isBefore(today)) {
            String expStr = the.getNgayHetHan() != null ? the.getNgayHetHan().format(DATE_VN_FMT) : "không xác định";
            throw new BusinessException("CARD_EXPIRED",
                    "Thẻ bảo hiểm '" + the.getMaTheTu() + "' đã hết hạn vào ngày " + expStr
                            + ". Vui lòng liên hệ quầy tiếp nhận để gia hạn thẻ.");
        }

        int tuoi = greetingHelper.calculateExactAge(bn.getNgaySinh(), today);
        String danhXung = greetingHelper.resolveSalutation(tuoi, bn.getGioiTinh());
        String loiChao = greetingHelper.buildGreeting(bn.getHoTen(), bn.getNgaySinh(), bn.getGioiTinh(), today);

        return KioskPatientSessionDto.builder()
                .maBenhNhan(bn.getMaBenhNhan())
                .maTheTu(the.getMaTheTu())
                .hoTen(bn.getHoTen())
                .ngaySinh(bn.getNgaySinh())
                .gioiTinh(bn.getGioiTinh())
                .tuoi(tuoi)
                .danhXung(danhXung)
                .loiChao(loiChao)
                .maLoaiBH(loai.getMaLoaiBH())
                .tenLoaiBH(loai.getTenLoaiBH())
                .tyLeChiTra(loai.getTyLeChiTra())
                .mucToiDa(loai.getMucToiDa())
                .moTaQuyenLoi(formatInsuranceBenefitDescription(loai))
                .ngayHetHan(the.getNgayHetHan())
                .trangThaiThe(the.getTrangThai())
                .build();
    }

    /**
     * UC07 (M02): Danh sách chuyên khoa 'Đang sử dụng' kèm số lượng bác sĩ trực trong ca hiện tại.
     */
    @Transactional(readOnly = true)
    public List<KioskSpecialtyDto> getActiveSpecialtiesForKiosk() {
        List<ChuyenKhoa> specialties = entityManager.createQuery(
                        "SELECT ck FROM ChuyenKhoa ck " +
                                "WHERE ck.trangThai = :active " +
                                "ORDER BY ck.tenChuyenKhoa ASC",
                        ChuyenKhoa.class)
                .setParameter("active", AppConstants.DM_DANG_SU_DUNG)
                .getResultList();

        var currentShiftOpt = getCurrentActiveShift();
        Map<String, Integer> doctorCountBySpecialty = new HashMap<>();

        if (currentShiftOpt.isPresent()) {
            var activeShift = currentShiftOpt.get();
            List<Object[]> counts = entityManager.createQuery(
                            "SELECT lt.bacSi.chuyenKhoa.maChuyenKhoa, COUNT(DISTINCT lt.bacSi.maBacSi) " +
                                    "FROM LichTruc lt " +
                                    "WHERE lt.ngayTruc = :ngayTruc " +
                                    "AND lt.caTruc.maCaTruc = :maCaTruc " +
                                    "AND lt.bacSi.trangThai = :bsActive " +
                                    "GROUP BY lt.bacSi.chuyenKhoa.maChuyenKhoa",
                            Object[].class)
                    .setParameter("ngayTruc", activeShift.ngayTruc())
                    .setParameter("maCaTruc", activeShift.caTruc().getMaCaTruc())
                    .setParameter("bsActive", AppConstants.BS_DANG_LAM_VIEC)
                    .getResultList();

            for (Object[] row : counts) {
                doctorCountBySpecialty.put((String) row[0], ((Number) row[1]).intValue());
            }
        }

        List<KioskSpecialtyDto> result = new ArrayList<>();
        for (ChuyenKhoa ck : specialties) {
            result.add(new KioskSpecialtyDto(
                    ck.getMaChuyenKhoa(),
                    ck.getTenChuyenKhoa(),
                    ck.getDonGiaKham(),
                    doctorCountBySpecialty.getOrDefault(ck.getMaChuyenKhoa(), 0)
            ));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ChuyenKhoa getActiveSpecialtyById(String maChuyenKhoa) {
        ChuyenKhoa ck = chuyenKhoaRepository.findById(maChuyenKhoa).orElse(null);
        if (ck == null || !AppConstants.DM_DANG_SU_DUNG.equals(ck.getTrangThai())) {
            throw new BusinessException("SPECIALTY_UNAVAILABLE",
                    "Chuyên khoa được chọn không tồn tại hoặc đã ngừng sử dụng.");
        }
        return ck;
    }

    /**
     * UC08 (Flowchart 2 - M03): Lọc bác sĩ đang trực thuộc chuyên khoa trong ca hiện tại (BR03).
     */
    @Transactional(readOnly = true)
    public List<KioskDoctorQueueDto> getOnDutyDoctorsForSpecialty(String maChuyenKhoa) {
        var currentShiftOpt = getCurrentActiveShift();
        if (currentShiftOpt.isEmpty()) {
            return List.of();
        }
        var activeShift = currentShiftOpt.get();

        List<LichTruc> schedules = entityManager.createQuery(
                        "SELECT lt FROM LichTruc lt " +
                                "JOIN FETCH lt.bacSi bs " +
                                "JOIN FETCH lt.caTruc ca " +
                                "WHERE lt.ngayTruc = :ngayTruc " +
                                "AND ca.maCaTruc = :maCaTruc " +
                                "AND bs.chuyenKhoa.maChuyenKhoa = :maChuyenKhoa " +
                                "AND bs.trangThai = :bsActive " +
                                "ORDER BY lt.maPhongKham ASC, bs.hoTen ASC",
                        LichTruc.class)
                .setParameter("ngayTruc", activeShift.ngayTruc())
                .setParameter("maCaTruc", activeShift.caTruc().getMaCaTruc())
                .setParameter("maChuyenKhoa", maChuyenKhoa)
                .setParameter("bsActive", AppConstants.BS_DANG_LAM_VIEC)
                .getResultList();

        List<KioskDoctorQueueDto> result = new ArrayList<>();
        for (LichTruc lt : schedules) {
            QueueRealtimePayload snapshot = queueRealtimeService.buildCurrentQueueSnapshot(
                    lt.getBacSi().getMaBacSi(), lt.getMaLichTruc(), "SNAPSHOT");
            result.add(KioskDoctorQueueDto.builder()
                    .maBacSi(lt.getBacSi().getMaBacSi())
                    .maLichTruc(lt.getMaLichTruc())
                    .hoTen(lt.getBacSi().getHoTen())
                    .trinhDo(lt.getBacSi().getTrinhDo())
                    .maPhongKham(lt.getMaPhongKham())
                    .tenCaTruc(lt.getCaTruc().getTenCaTruc())
                    .sttDangKham(snapshot.getSttDangKham())
                    .soNguoiCho(snapshot.getSoNguoiCho())
                    .build());
        }
        return result;
    }

    /**
     * UC08 (Flowchart 2): Cấp STT mới khóa theo {@code MaLichTruc} (không reset lúc 00:00).
     * Gọi Stored Procedure {@code sp_CapSoThuTu(@MaBenhNhan, @MaLichTruc, @MaLuotDK OUT, @SoThuTuMoi OUT)} trên SQL Server.
     */
    @Transactional
    public QueueTicketBm3Dto registerQueueNumber(String maBenhNhan, Integer maLichTruc) {
        if (maBenhNhan == null || maBenhNhan.isBlank() || maLichTruc == null) {
            throw new BusinessException("INVALID_REGISTRATION_PARAMS",
                    "Thiếu thông tin bệnh nhân hoặc lịch trực để cấp số thứ tự.");
        }

        LichTruc lichTruc = entityManager.find(LichTruc.class, maLichTruc);
        if (lichTruc == null) {
            throw new BusinessException("SCHEDULE_NOT_FOUND",
                    "Lịch trực của bác sĩ không tồn tại. Vui lòng chọn lại bác sĩ.");
        }

        BacSi bacSi = lichTruc.getBacSi();
        if (!AppConstants.BS_DANG_LAM_VIEC.equals(bacSi.getTrangThai())) {
            throw new BusinessException("DOCTOR_UNAVAILABLE",
                    "Bác sĩ hiện đang tạm nghỉ. Vui lòng chọn bác sĩ khác.");
        }

        var activeShift = getCurrentActiveShift()
                .orElseThrow(() -> new BusinessException("NO_ACTIVE_SHIFT",
                        "Hiện không nằm trong khung giờ ca trực nào của bệnh viện."));
        if (!lichTruc.getNgayTruc().equals(activeShift.ngayTruc())
                || !lichTruc.getCaTruc().getMaCaTruc().equals(activeShift.caTruc().getMaCaTruc())) {
            throw new BusinessException("SHIFT_MISMATCH",
                    "Ca trực đã chuyển sang khung giờ mới. Vui lòng tải lại danh sách bác sĩ trực.");
        }

        Integer createdMaLuotDK = shouldUseSqlServerStoredProc()
                ? issueQueueNumberViaStoredProc(maBenhNhan, maLichTruc)
                : issueQueueNumberViaJpaLock(maBenhNhan, maLichTruc);

        scheduleRealtimeBroadcastAfterCommit(bacSi.getMaBacSi(), maLichTruc);
        return getQueueTicketBm3(createdMaLuotDK);
    }

    @Transactional(readOnly = true)
    public QueueTicketBm3Dto getQueueTicketBm3(Integer maLuotDK) {
        List<LuotDangKy> turns = entityManager.createQuery(
                        "SELECT l FROM LuotDangKy l " +
                                "JOIN FETCH l.benhNhan bn " +
                                "JOIN FETCH l.lichTruc lt " +
                                "JOIN FETCH lt.bacSi bs " +
                                "JOIN FETCH bs.chuyenKhoa ck " +
                                "JOIN FETCH lt.caTruc ca " +
                                "WHERE l.maLuotDK = :maLuotDK",
                        LuotDangKy.class)
                .setParameter("maLuotDK", maLuotDK)
                .setMaxResults(1)
                .getResultList();

        if (turns.isEmpty()) {
            throw new BusinessException("TICKET_NOT_FOUND", "Không tìm thấy phiếu số thứ tự mã " + maLuotDK + ".");
        }

        LuotDangKy turn = turns.get(0);
        TheBaoHiem the = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t WHERE t.benhNhan.maBenhNhan = :maBn",
                        TheBaoHiem.class)
                .setParameter("maBn", turn.getBenhNhan().getMaBenhNhan())
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);

        CaTruc ca = turn.getLichTruc().getCaTruc();
        BacSi bs = turn.getLichTruc().getBacSi();

        return QueueTicketBm3Dto.builder()
                .maLuotDK(turn.getMaLuotDK())
                .soThuTu(turn.getSoThuTu())
                .ngayKham(turn.getLichTruc().getNgayTruc())
                .gioCap(turn.getThoiGianDangKy())
                .hoTenBenhNhan(turn.getBenhNhan().getHoTen())
                .maTheTu(the != null ? the.getMaTheTu() : "--")
                .tenChuyenKhoa(bs.getChuyenKhoa().getTenChuyenKhoa())
                .tenCaTruc(ca.getTenCaTruc())
                .khungGioCa(ca.getGioBatDau().format(TIME_FMT) + " – " + ca.getGioKetThuc().format(TIME_FMT))
                .trinhDoBacSi(bs.getTrinhDo())
                .tenBacSi(bs.getHoTen())
                .maPhongKham(turn.getLichTruc().getMaPhongKham())
                .build();
    }

    /**
     * Gọi đúng Stored Procedure {@code sp_CapSoThuTu} trong V3__stored_procedures.sql của Me.
     */
    private Integer issueQueueNumberViaStoredProc(String maBenhNhan, Integer maLichTruc) {
        SimpleJdbcCall jdbcCall = new SimpleJdbcCall(jdbcTemplate)
                .withProcedureName("sp_CapSoThuTu")
                .withoutProcedureColumnMetaDataAccess()
                .declareParameters(
                        new SqlParameter("MaBenhNhan", Types.VARCHAR),
                        new SqlParameter("MaLichTruc", Types.INTEGER),
                        new SqlOutParameter("MaLuotDK", Types.INTEGER),
                        new SqlOutParameter("SoThuTuMoi", Types.INTEGER)
                );

        Map<String, Object> inParams = new HashMap<>();
        inParams.put("MaBenhNhan", maBenhNhan);
        inParams.put("MaLichTruc", maLichTruc);

        Map<String, Object> out = jdbcCall.execute(inParams);
        Number maLuotDK = (Number) out.get("MaLuotDK");
        if (maLuotDK == null) {
            throw new BusinessException("QUEUE_ISSUE_FAILED",
                    "Không thể cấp số thứ tự từ Stored Procedure sp_CapSoThuTu. Vui lòng thử lại.");
        }
        entityManager.clear();
        return maLuotDK.intValue();
    }

    private Integer issueQueueNumberViaJpaLock(String maBenhNhan, Integer maLichTruc) {
        LichTruc lockedSchedule = entityManager.find(LichTruc.class, maLichTruc, LockModeType.PESSIMISTIC_WRITE);
        BenhNhan benhNhan = entityManager.find(BenhNhan.class, maBenhNhan);
        if (lockedSchedule == null || benhNhan == null) {
            throw new BusinessException("QUEUE_ISSUE_FAILED", "Không tìm thấy lịch trực hoặc bệnh nhân hợp lệ.");
        }

        Integer maxStt = entityManager.createQuery(
                        "SELECT COALESCE(MAX(l.soThuTu), 0) FROM LuotDangKy l WHERE l.lichTruc.maLichTruc = :maLt",
                        Integer.class)
                .setParameter("maLt", maLichTruc)
                .getSingleResult();

        LuotDangKy turn = LuotDangKy.builder()
                .benhNhan(benhNhan)
                .lichTruc(lockedSchedule)
                .soThuTu((maxStt != null ? maxStt : 0) + 1)
                .thoiGianDangKy(LocalDateTime.now())
                .trangThai(AppConstants.LUOT_CHO_KHAM)
                .build();
        entityManager.persist(turn);
        entityManager.flush();
        return turn.getMaLuotDK();
    }

    private void scheduleRealtimeBroadcastAfterCommit(String maBacSi, Integer maLichTruc) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    queueRealtimeService.broadcastQueueUpdate(
                            maBacSi, maLichTruc, QueueRealtimePayload.EVENT_REGISTERED);
                }
            });
        } else {
            queueRealtimeService.broadcastQueueUpdate(
                    maBacSi, maLichTruc, QueueRealtimePayload.EVENT_REGISTERED);
        }
    }

    private boolean shouldUseSqlServerStoredProc() {
        if ("true".equalsIgnoreCase(useStoredProcMode)) {
            return true;
        }
        if ("false".equalsIgnoreCase(useStoredProcMode)) {
            return false;
        }
        try (Connection conn = dataSource.getConnection()) {
            String productName = conn.getMetaData().getDatabaseProductName();
            return productName != null && productName.toLowerCase(Locale.ROOT).contains("sql server");
        } catch (Exception ex) {
            log.warn("Không thể nhận diện loại CSDL, dùng khóa JPA dự phòng: {}", ex.getMessage());
            return false;
        }
    }

    public String sanitizeMagneticCardInput(String rawInput) {
        if (rawInput == null) {
            return "";
        }
        String cleaned = rawInput.trim()
                .replaceAll("^[;:%?]+", "")
                .replaceAll("[;:%?\\r\\n]+$", "")
                .trim();
        int sepIdx = cleaned.indexOf('=');
        if (sepIdx > 0) {
            cleaned = cleaned.substring(0, sepIdx).trim();
        }
        return cleaned;
    }

    private String formatInsuranceBenefitDescription(LoaiBaoHiem loai) {
        if (loai == null || AppConstants.MA_BH_KHONG_BAO_HIEM.equalsIgnoreCase(loai.getMaLoaiBH())) {
            return "Không bảo hiểm (Khám dịch vụ — chi trả 0%)";
        }
        NumberFormat vnd = NumberFormat.getInstance(Locale.of("vi", "VN"));
        String percent = loai.getTyLeChiTra() != null
                ? loai.getTyLeChiTra().stripTrailingZeros().toPlainString()
                : "0";
        String cap = loai.getMucToiDa() != null ? vnd.format(loai.getMucToiDa()) + "đ" : "0đ";
        return loai.getTenLoaiBH() + " (" + percent + "%, tối đa " + cap + ")";
    }
}
