package com.ehealthcare.ehealthcare.service.clinic;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.clinic.ClinicQueueItemDto;
import com.ehealthcare.ehealthcare.dto.clinic.ClinicWorkspaceDto;
import com.ehealthcare.ehealthcare.dto.clinic.MedicalHistoryResponseDto;
import com.ehealthcare.ehealthcare.dto.clinic.NextPatientCallResponse;
import com.ehealthcare.ehealthcare.dto.clinic.PatientBm2SummaryDto;
import com.ehealthcare.ehealthcare.dto.clinic.PhieuKhamBm4Dto;
import com.ehealthcare.ehealthcare.dto.patient.HealthRecordItemDto;
import com.ehealthcare.ehealthcare.dto.realtime.QueueRealtimePayload;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.CaTruc;
import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.HoSoSucKhoe;
import com.ehealthcare.ehealthcare.entity.LichTruc;
import com.ehealthcare.ehealthcare.entity.LuotDangKy;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.repository.BenhNhanRepository;
import com.ehealthcare.ehealthcare.repository.CaTrucRepository;
import com.ehealthcare.ehealthcare.repository.LuotDangKyRepository;
import com.ehealthcare.ehealthcare.service.kiosk.KioskGreetingHelper;
import com.ehealthcare.ehealthcare.service.realtime.QueueRealtimeService;
import com.ehealthcare.ehealthcare.util.ShiftUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Dịch vụ điều phối Hàng đợi Phòng khám (UC09), Lịch sử khám chỉ đọc (M05b)
 * và trọn vẹn thuật toán Flowchart 4 — Gọi STT tiếp theo &amp; Đánh dấu vắng mặt (UC12).
 * (Thành viên 2 phụ trách — khớp 100% lược đồ V1__init_schema.sql của Me).
 */
@Service
@RequiredArgsConstructor
public class ClinicQueueService {

    private static final DateTimeFormatter DATE_VN_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @PersistenceContext
    private EntityManager entityManager;

    private final CaTrucRepository caTrucRepository;
    private final BenhNhanRepository benhNhanRepository;
    private final LuotDangKyRepository luotDangKyRepository;
    private final ShiftUtils shiftUtils;
    private final QueueRealtimeService queueRealtimeService;
    private final KioskGreetingHelper greetingHelper;
    private final ClinicExamService clinicExamService;

    /**
     * Xác định hồ sơ Bác sĩ theo {@code maNhanVien} hoặc {@code tenDangNhap} của tài khoản đang đăng nhập.
     */
    @Transactional(readOnly = true)
    public BacSi resolveLoggedInDoctor(String maNhanVien, String tenDangNhap) {
        if ((maNhanVien == null || maNhanVien.isBlank()) && (tenDangNhap == null || tenDangNhap.isBlank())) {
            throw new BusinessException("DOCTOR_UNAUTHENTICATED", "Vui lòng đăng nhập bằng tài khoản Bác sĩ.");
        }

        List<BacSi> matched = entityManager.createQuery(
                        "SELECT bs FROM BacSi bs " +
                                "JOIN FETCH bs.chuyenKhoa ck " +
                                "LEFT JOIN FETCH bs.taiKhoan tk " +
                                "WHERE (:maNv IS NOT NULL AND tk.maNhanVien = :maNv) " +
                                "OR (:uname IS NOT NULL AND LOWER(tk.tenDangNhap) = :uname) " +
                                "OR (:code IS NOT NULL AND UPPER(bs.maBacSi) = :code)",
                        BacSi.class)
                .setParameter("maNv", maNhanVien)
                .setParameter("uname", tenDangNhap != null ? tenDangNhap.trim().toLowerCase() : null)
                .setParameter("code", tenDangNhap != null ? tenDangNhap.trim().toUpperCase() : null)
                .setMaxResults(1)
                .getResultList();

        if (matched.isEmpty()) {
            throw new BusinessException("DOCTOR_PROFILE_NOT_FOUND",
                    "Tài khoản hiện tại chưa được liên kết với hồ sơ Bác sĩ nào trong bảng BacSi (MaNhanVien).");
        }
        return matched.get(0);
    }

    /**
     * UC09 (M05a): Nạp hàng đợi theo {@code MaLichTruc} tăng dần STT &amp; 5 chỉ số BM2 mới nhất.
     */
    @Transactional(readOnly = true)
    public ClinicWorkspaceDto loadWorkspace(BacSi bacSi) {
        ClinicWorkspaceDto ws = ClinicWorkspaceDto.builder()
                .maBacSi(bacSi.getMaBacSi())
                .tenBacSiDayDu(formatDoctorFullName(bacSi))
                .maChuyenKhoa(bacSi.getChuyenKhoa().getMaChuyenKhoa())
                .tenChuyenKhoa(bacSi.getChuyenKhoa().getTenChuyenKhoa())
                .maPhongKham(bacSi.getPhongMacDinh())
                .build();

        Optional<ShiftUtils.ActiveShift> activeShiftOpt = resolveCurrentShift();
        if (activeShiftOpt.isEmpty()) {
            ws.setHasActiveSchedule(false);
            ws.setTenCaTruc("Ngoài giờ ca trực");
            ws.setNgayTrucDisplay(LocalDate.now().format(DATE_VN_FMT));
            ws.setScheduleStatusMessage("Hiện không nằm trong khung giờ ca trực nào theo bảng cấu hình CaTruc.");
            return ws;
        }

        ShiftUtils.ActiveShift activeShift = activeShiftOpt.get();
        ws.setTenCaTruc(activeShift.getHeaderDisplay());
        ws.setNgayTrucDisplay(activeShift.ngayTruc().format(DATE_VN_FMT));

        Optional<LichTruc> scheduleOpt = findDoctorCurrentSchedule(bacSi.getMaBacSi(), activeShift);
        if (scheduleOpt.isEmpty()) {
            ws.setHasActiveSchedule(false);
            ws.setScheduleStatusMessage("Bác sĩ chưa được phân công lịch trực trong " + activeShift.getHeaderDisplay()
                    + " ngày " + activeShift.ngayTruc().format(DATE_VN_FMT) + ".");
            return ws;
        }

        LichTruc schedule = scheduleOpt.get();
        ws.setHasActiveSchedule(true);
        ws.setMaLichTruc(schedule.getMaLichTruc());
        ws.setMaPhongKham(schedule.getMaPhongKham());

        List<LuotDangKy> turns = entityManager.createQuery(
                        "SELECT l FROM LuotDangKy l " +
                                "JOIN FETCH l.benhNhan bn " +
                                "WHERE l.lichTruc.maLichTruc = :maLt " +
                                "ORDER BY l.soThuTu ASC",
                        LuotDangKy.class)
                .setParameter("maLt", schedule.getMaLichTruc())
                .getResultList();

        Map<String, TheBaoHiem> cardByPatient = loadCardsForTurns(turns);
        Map<Integer, PhieuKham> examByTurn = loadExamsForTurns(turns);

        LocalDate today = LocalDate.now();
        List<ClinicQueueItemDto> queueDtos = new ArrayList<>();
        ClinicQueueItemDto currentExamining = null;
        long waitingCount = 0;

        for (LuotDangKy turn : turns) {
            BenhNhan bn = turn.getBenhNhan();
            TheBaoHiem card = cardByPatient.get(bn.getMaBenhNhan());
            PhieuKham pk = examByTurn.get(turn.getMaLuotDK());

            ClinicQueueItemDto item = ClinicQueueItemDto.builder()
                    .maLuotDK(turn.getMaLuotDK())
                    .soThuTu(turn.getSoThuTu())
                    .maBenhNhan(bn.getMaBenhNhan())
                    .hoTenBenhNhan(bn.getHoTen())
                    .gioiTinh(bn.getGioiTinh())
                    .tuoi(greetingHelper.calculateExactAge(bn.getNgaySinh(), today))
                    .maTheTu(card != null ? card.getMaTheTu() : "--")
                    .tenLoaiBH(card != null && card.getLoaiBaoHiem() != null
                            ? card.getLoaiBaoHiem().getTenLoaiBH() : "Không BH")
                    .trangThai(turn.getTrangThai())
                    .thoiGianDangKy(turn.getThoiGianDangKy())
                    .daLuuPhieuKham(pk != null)
                    .maPhieuKham(pk != null ? pk.getMaPhieuKham() : null)
                    .build();

            queueDtos.add(item);

            if (AppConstants.LUOT_CHO_KHAM.equals(turn.getTrangThai())) {
                waitingCount++;
            }
            if (AppConstants.LUOT_DANG_KHAM.equals(turn.getTrangThai()) && currentExamining == null) {
                currentExamining = item;
            }
        }

        ws.setQueueItems(queueDtos);
        ws.setSoNguoiCho(waitingCount);
        ws.setCurrentPatient(currentExamining);

        if (currentExamining != null) {
            ws.setCurrentPatientBm2(loadLatestBm2Summary(currentExamining.getMaBenhNhan()));
            ws.setCurrentPhieuKham(clinicExamService.findPhieuKhamByLuot(currentExamining.getMaLuotDK()));
        }

        return ws;
    }

    /**
     * UC12 — Trọn vẹn Flowchart 4:
     * - Alt 1a (đầu ca): bỏ qua đóng lượt cũ, gọi thẳng STT chờ nhỏ nhất.
     * - Đã lưu phiếu khám: chuyển lượt cũ sang 'Đã khám' -> gọi kế tiếp.
     * - Ex 2b (chưa lưu phiếu khám): hiện cảnh báo xác nhận; nếu xác nhận -> chuyển sang 'Vắng mặt' (không gán 'Đã khám').
     * - Alt 3a (hết hàng đợi): phát WebSocket xóa STT đang khám trên Kiosk M03.
     */
    @Transactional
    public NextPatientCallResponse callNextPatient(BacSi bacSi, boolean confirmSkipWithoutExam) {
        LichTruc lockedSchedule = lockCurrentDoctorSchedule(bacSi);
        Integer maLichTruc = lockedSchedule.getMaLichTruc();

        LuotDangKy currentTurn = findFirstTurnByStatus(maLichTruc, AppConstants.LUOT_DANG_KHAM);

        if (currentTurn != null) {
            boolean hasSavedExam = existsPhieuKhamForTurn(currentTurn.getMaLuotDK());
            if (hasSavedExam) {
                currentTurn.setTrangThai(AppConstants.LUOT_DA_KHAM);
                luotDangKyRepository.save(currentTurn);
            } else {
                if (!confirmSkipWithoutExam) {
                    return NextPatientCallResponse.builder()
                            .success(false)
                            .requiresConfirmation(true)
                            .queueEmpty(false)
                            .message("Bệnh nhân STT " + String.format("%02d", currentTurn.getSoThuTu())
                                    + " (" + currentTurn.getBenhNhan().getHoTen() + ") chưa được lưu Phiếu khám bệnh! "
                                    + "Nếu tiếp tục chuyển lượt, lượt này sẽ được chuyển sang 'Vắng mặt' "
                                    + "(không gán 'Đã khám' để tránh phát sinh phiếu rỗng). Bạn có chắc chắn muốn tiếp tục?")
                            .build();
                }
                currentTurn.setTrangThai(AppConstants.LUOT_VANG_MAT);
                luotDangKyRepository.save(currentTurn);
            }
        }

        return advanceToNextWaitingTurn(bacSi, maLichTruc, QueueRealtimePayload.EVENT_CALLED_NEXT);
    }

    /**
     * FR25 / UC12 — Đánh dấu Vắng mặt.
     * CẤM đánh dấu 'Vắng mặt' đối với lượt đã lưu phiếu khám bệnh!
     */
    @Transactional
    public NextPatientCallResponse markCurrentPatientAbsent(BacSi bacSi) {
        LichTruc lockedSchedule = lockCurrentDoctorSchedule(bacSi);
        Integer maLichTruc = lockedSchedule.getMaLichTruc();

        LuotDangKy currentTurn = findFirstTurnByStatus(maLichTruc, AppConstants.LUOT_DANG_KHAM);
        if (currentTurn == null) {
            throw new BusinessException("NO_ACTIVE_TURN",
                    "Hiện chưa có bệnh nhân nào ở trạng thái 'Đang khám' để đánh dấu vắng mặt.");
        }

        if (existsPhieuKhamForTurn(currentTurn.getMaLuotDK())) {
            throw new BusinessException("ABSENT_FORBIDDEN_EXAM_SAVED",
                    "Cấm đánh dấu 'Vắng mặt' đối với lượt STT "
                            + String.format("%02d", currentTurn.getSoThuTu())
                            + " vì đã lưu phiếu khám bệnh! Vui lòng bấm 'Gọi STT tiếp theo'.");
        }

        currentTurn.setTrangThai(AppConstants.LUOT_VANG_MAT);
        luotDangKyRepository.save(currentTurn);

        return advanceToNextWaitingTurn(bacSi, maLichTruc, QueueRealtimePayload.EVENT_MARKED_ABSENT);
    }

    /**
     * UC09 (M05b): Popup chỉ đọc Lịch sử khám bệnh (lọc thời gian/khoa), đơn thuốc cũ &amp; diễn biến BM2 qua các năm.
     */
    @Transactional(readOnly = true)
    public MedicalHistoryResponseDto getReadOnlyMedicalHistory(String maBenhNhan,
                                                               LocalDate tuNgay,
                                                               LocalDate denNgay,
                                                               String maChuyenKhoa) {
        if (tuNgay != null && denNgay != null && tuNgay.isAfter(denNgay)) {
            throw new BusinessException("INVALID_DATE_RANGE",
                    "Ngày bắt đầu ('Từ ngày') không được lớn hơn ngày kết thúc ('Đến ngày').");
        }

        PatientBm2SummaryDto patientSummary = loadLatestBm2Summary(maBenhNhan);

        StringBuilder jpql = new StringBuilder(
                "SELECT p FROM PhieuKham p " +
                        "JOIN FETCH p.benhNhan bn " +
                        "JOIN FETCH p.bacSi bs " +
                        "JOIN FETCH p.chuyenKhoa ck " +
                        "JOIN FETCH p.luotDangKy l " +
                        "JOIN FETCH l.lichTruc lt " +
                        "WHERE bn.maBenhNhan = :maBn ");
        if (tuNgay != null) {
            jpql.append("AND p.ngayGioKham >= :tuDateTime ");
        }
        if (denNgay != null) {
            jpql.append("AND p.ngayGioKham <= :denDateTime ");
        }
        if (maChuyenKhoa != null && !maChuyenKhoa.isBlank()) {
            jpql.append("AND ck.maChuyenKhoa = :maCk ");
        }
        jpql.append("ORDER BY p.ngayGioKham DESC");

        var query = entityManager.createQuery(jpql.toString(), PhieuKham.class)
                .setParameter("maBn", maBenhNhan);
        if (tuNgay != null) {
            query.setParameter("tuDateTime", LocalDateTime.of(tuNgay, LocalTime.MIN));
        }
        if (denNgay != null) {
            query.setParameter("denDateTime", LocalDateTime.of(denNgay, LocalTime.MAX));
        }
        if (maChuyenKhoa != null && !maChuyenKhoa.isBlank()) {
            query.setParameter("maCk", maChuyenKhoa.trim());
        }

        List<PhieuKhamBm4Dto> examDtos = new ArrayList<>();
        for (PhieuKham pk : query.getResultList()) {
            List<ChiTietDonThuoc> lines = entityManager.createQuery(
                            "SELECT c FROM ChiTietDonThuoc c JOIN FETCH c.thuoc " +
                                    "WHERE c.phieuKham.maPhieuKham = :maPk ORDER BY c.maCTDonThuoc ASC",
                            ChiTietDonThuoc.class)
                    .setParameter("maPk", pk.getMaPhieuKham())
                    .getResultList();
            examDtos.add(clinicExamService.toBm4Dto(pk, lines));
        }

        List<HoSoSucKhoe> records = entityManager.createQuery(
                        "SELECT h FROM HoSoSucKhoe h JOIN FETCH h.nhanVien " +
                                "WHERE h.benhNhan.maBenhNhan = :maBn " +
                                "ORDER BY h.namCapNhat ASC, h.ngayDo ASC, h.maHoSoSK ASC",
                        HoSoSucKhoe.class)
                .setParameter("maBn", maBenhNhan)
                .getResultList();

        List<HealthRecordItemDto> healthTrends = records.stream()
                .map(h -> HealthRecordItemDto.builder()
                        .maHoSoSK(h.getMaHoSoSK())
                        .namCapNhat(h.getNamCapNhat())
                        .ngayDo(h.getNgayDo())
                        .chieuCao(h.getChieuCao())
                        .canNang(h.getCanNang())
                        .nhipTim(h.getNhipTim())
                        .ghiChu(h.getGhiChu())
                        .nguoiCapNhat(h.getNhanVien() != null ? h.getNhanVien().getHoTen() : "--")
                        .build())
                .toList();

        MedicalHistoryResponseDto res = MedicalHistoryResponseDto.builder()
                .patientInfo(patientSummary)
                .pastExams(examDtos)
                .healthTrends(healthTrends)
                .build();

        if (!healthTrends.isEmpty()) {
            int firstYear = healthTrends.get(0).getNamCapNhat();
            int lastYear = healthTrends.get(healthTrends.size() - 1).getNamCapNhat();
            res.setYearRangeLabel(firstYear == lastYear ? String.valueOf(firstYear) : firstYear + " – " + lastYear);
            res.setWeightTrendSummary(healthTrends.stream()
                    .map(h -> stripTrailingZeros(h.getCanNang()))
                    .collect(Collectors.joining(" → ")) + " kg");
            res.setHeightTrendSummary(healthTrends.stream()
                    .map(h -> stripTrailingZeros(h.getChieuCao()))
                    .collect(Collectors.joining(" → ")) + " cm");
            res.setHeartRateTrendSummary(healthTrends.stream()
                    .map(h -> h.getNhipTim() != null ? String.valueOf(h.getNhipTim()) : "--")
                    .collect(Collectors.joining(" → ")) + " l/p");
        } else {
            res.setYearRangeLabel("Chưa có dữ liệu");
            res.setWeightTrendSummary("--");
            res.setHeightTrendSummary("--");
            res.setHeartRateTrendSummary("--");
        }

        return res;
    }

    @Transactional(readOnly = true)
    public List<ChuyenKhoa> getAllSpecialtiesForFilter() {
        return entityManager.createQuery(
                        "SELECT ck FROM ChuyenKhoa ck ORDER BY ck.tenChuyenKhoa ASC", ChuyenKhoa.class)
                .getResultList();
    }

    private NextPatientCallResponse advanceToNextWaitingTurn(BacSi bacSi, Integer maLichTruc, String primaryEvent) {
        LuotDangKy nextWaiting = findFirstTurnByStatus(maLichTruc, AppConstants.LUOT_CHO_KHAM);

        boolean queueEmpty;
        String message;
        String eventToBroadcast;

        if (nextWaiting != null) {
            nextWaiting.setTrangThai(AppConstants.LUOT_DANG_KHAM);
            luotDangKyRepository.saveAndFlush(nextWaiting);

            queueEmpty = false;
            message = "Đã mời bệnh nhân STT " + String.format("%02d", nextWaiting.getSoThuTu())
                    + " — " + nextWaiting.getBenhNhan().getHoTen() + " vào phòng khám.";
            eventToBroadcast = primaryEvent;
        } else {
            entityManager.flush();
            queueEmpty = true;
            message = "Hết danh sách chờ trong ca trực hiện tại.";
            eventToBroadcast = QueueRealtimePayload.EVENT_QUEUE_EMPTY;
        }

        scheduleBroadcastAfterCommit(bacSi.getMaBacSi(), maLichTruc, eventToBroadcast);
        return NextPatientCallResponse.builder()
                .success(true)
                .requiresConfirmation(false)
                .queueEmpty(queueEmpty)
                .message(message)
                .workspace(loadWorkspace(bacSi))
                .build();
    }

    private LichTruc lockCurrentDoctorSchedule(BacSi bacSi) {
        ShiftUtils.ActiveShift activeShift = resolveCurrentShift()
                .orElseThrow(() -> new BusinessException("NO_ACTIVE_SHIFT",
                        "Hiện không nằm trong khung giờ ca trực nào."));
        LichTruc schedule = findDoctorCurrentSchedule(bacSi.getMaBacSi(), activeShift)
                .orElseThrow(() -> new BusinessException("NO_DOCTOR_SCHEDULE",
                        "Bác sĩ chưa có lịch phân công trong " + activeShift.getHeaderDisplay() + "."));
        return entityManager.find(LichTruc.class, schedule.getMaLichTruc(), LockModeType.PESSIMISTIC_WRITE);
    }

    private Optional<ShiftUtils.ActiveShift> resolveCurrentShift() {
        List<CaTruc> shifts = caTrucRepository.findAll();
        return shiftUtils.resolveCurrentShift(shifts);
    }

    private Optional<LichTruc> findDoctorCurrentSchedule(String maBacSi, ShiftUtils.ActiveShift activeShift) {
        List<LichTruc> list = entityManager.createQuery(
                        "SELECT lt FROM LichTruc lt JOIN FETCH lt.caTruc ca " +
                                "WHERE lt.bacSi.maBacSi = :maBs AND lt.ngayTruc = :ngay AND ca.maCaTruc = :maCa",
                        LichTruc.class)
                .setParameter("maBs", maBacSi)
                .setParameter("ngay", activeShift.ngayTruc())
                .setParameter("maCa", activeShift.caTruc().getMaCaTruc())
                .setMaxResults(1)
                .getResultList();
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    private LuotDangKy findFirstTurnByStatus(Integer maLichTruc, String trangThai) {
        List<LuotDangKy> list = entityManager.createQuery(
                        "SELECT l FROM LuotDangKy l JOIN FETCH l.benhNhan " +
                                "WHERE l.lichTruc.maLichTruc = :maLt AND l.trangThai = :tt " +
                                "ORDER BY l.soThuTu ASC",
                        LuotDangKy.class)
                .setParameter("maLt", maLichTruc)
                .setParameter("tt", trangThai)
                .setMaxResults(1)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    private boolean existsPhieuKhamForTurn(Integer maLuotDK) {
        Long count = entityManager.createQuery(
                        "SELECT COUNT(p) FROM PhieuKham p WHERE p.luotDangKy.maLuotDK = :maLuotDK",
                        Long.class)
                .setParameter("maLuotDK", maLuotDK)
                .getSingleResult();
        return count != null && count > 0;
    }

    private PatientBm2SummaryDto loadLatestBm2Summary(String maBenhNhan) {
        BenhNhan bn = benhNhanRepository.findById(maBenhNhan)
                .orElseThrow(() -> new BusinessException("PATIENT_NOT_FOUND",
                        "Không tìm thấy hồ sơ bệnh nhân mã " + maBenhNhan + "."));

        TheBaoHiem card = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t WHERE t.benhNhan.maBenhNhan = :maBn",
                        TheBaoHiem.class)
                .setParameter("maBn", maBenhNhan)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);

        HoSoSucKhoe latest = entityManager.createQuery(
                        "SELECT h FROM HoSoSucKhoe h WHERE h.benhNhan.maBenhNhan = :maBn " +
                                "ORDER BY h.namCapNhat DESC, h.ngayDo DESC, h.maHoSoSK DESC",
                        HoSoSucKhoe.class)
                .setParameter("maBn", maBenhNhan)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);

        return PatientBm2SummaryDto.builder()
                .maBenhNhan(bn.getMaBenhNhan())
                .hoTen(bn.getHoTen())
                .gioiTinh(bn.getGioiTinh())
                .tuoi(greetingHelper.calculateExactAge(bn.getNgaySinh(), LocalDate.now()))
                .maTheTu(card != null ? card.getMaTheTu() : "--")
                .nhomMau(bn.getNhomMau())
                .yeuToRh(bn.getYeuToRh())
                .chieuCao(latest != null ? latest.getChieuCao() : null)
                .canNang(latest != null ? latest.getCanNang() : null)
                .nhipTim(latest != null ? latest.getNhipTim() : null)
                .ngayDo(latest != null ? latest.getNgayDo() : null)
                .build();
    }

    private Map<String, TheBaoHiem> loadCardsForTurns(List<LuotDangKy> turns) {
        Map<String, TheBaoHiem> map = new HashMap<>();
        if (turns.isEmpty()) return map;
        List<String> patientIds = turns.stream()
                .map(t -> t.getBenhNhan().getMaBenhNhan())
                .distinct()
                .toList();
        List<TheBaoHiem> cards = entityManager.createQuery(
                        "SELECT t FROM TheBaoHiem t JOIN FETCH t.loaiBaoHiem WHERE t.benhNhan.maBenhNhan IN :ids",
                        TheBaoHiem.class)
                .setParameter("ids", patientIds)
                .getResultList();
        for (TheBaoHiem c : cards) {
            map.putIfAbsent(c.getBenhNhan().getMaBenhNhan(), c);
        }
        return map;
    }

    private Map<Integer, PhieuKham> loadExamsForTurns(List<LuotDangKy> turns) {
        Map<Integer, PhieuKham> map = new HashMap<>();
        if (turns.isEmpty()) return map;
        List<Integer> turnIds = turns.stream().map(LuotDangKy::getMaLuotDK).toList();
        List<PhieuKham> exams = entityManager.createQuery(
                        "SELECT p FROM PhieuKham p WHERE p.luotDangKy.maLuotDK IN :turnIds",
                        PhieuKham.class)
                .setParameter("turnIds", turnIds)
                .getResultList();
        for (PhieuKham p : exams) {
            map.put(p.getLuotDangKy().getMaLuotDK(), p);
        }
        return map;
    }

    private void scheduleBroadcastAfterCommit(String maBacSi, Integer maLichTruc, String eventType) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    queueRealtimeService.broadcastQueueUpdate(maBacSi, maLichTruc, eventType);
                }
            });
        } else {
            queueRealtimeService.broadcastQueueUpdate(maBacSi, maLichTruc, eventType);
        }
    }

    private String formatDoctorFullName(BacSi bs) {
        return (bs.getTrinhDo() != null && !bs.getTrinhDo().isBlank())
                ? bs.getTrinhDo() + " " + bs.getHoTen()
                : bs.getHoTen();
    }

    private String stripTrailingZeros(BigDecimal val) {
        return val == null ? "--" : val.stripTrailingZeros().toPlainString();
    }
}
