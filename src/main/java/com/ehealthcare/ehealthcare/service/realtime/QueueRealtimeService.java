package com.ehealthcare.ehealthcare.service.realtime;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.dto.realtime.QueueRealtimePayload;
import com.ehealthcare.ehealthcare.entity.LuotDangKy;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Dịch vụ đẩy sự kiện cập nhật hàng đợi thời gian thực qua WebSocket tới {@code /topic/queue/{maBacSi}}.
 * (Thành viên 2 phụ trách — dùng chung cho TV1 UC08 &amp; TV2 UC12).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class QueueRealtimeService {

    public static final String QUEUE_TOPIC_PREFIX = "/topic/queue/";

    private final SimpMessagingTemplate messagingTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    public QueueRealtimePayload broadcastQueueUpdate(String maBacSi, Integer maLichTruc, String eventType) {
        QueueRealtimePayload payload = buildCurrentQueueSnapshot(maBacSi, maLichTruc, eventType);
        publish(payload);
        return payload;
    }

    public void publish(QueueRealtimePayload payload) {
        if (payload == null || payload.getMaBacSi() == null) {
            return;
        }
        String destination = QUEUE_TOPIC_PREFIX + payload.getMaBacSi();
        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.debug("Broadcast WebSocket -> {}: STT={}, waiting={}, event={}",
                    destination, payload.getSttDangKham(), payload.getSoNguoiCho(), payload.getEventType());
        } catch (Exception ex) {
            log.warn("Không thể gửi bản tin WebSocket tới {}: {}", destination, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public QueueRealtimePayload buildCurrentQueueSnapshot(String maBacSi, Integer maLichTruc, String eventType) {
        List<LuotDangKy> examining = entityManager.createQuery(
                        "SELECT l FROM LuotDangKy l JOIN FETCH l.benhNhan " +
                                "WHERE l.lichTruc.maLichTruc = :maLichTruc AND l.trangThai = :tt " +
                                "ORDER BY l.soThuTu ASC",
                        LuotDangKy.class)
                .setParameter("maLichTruc", maLichTruc)
                .setParameter("tt", AppConstants.LUOT_DANG_KHAM)
                .setMaxResults(1)
                .getResultList();

        Integer sttDangKham = null;
        String tenBenhNhan = null;
        if (!examining.isEmpty()) {
            LuotDangKy active = examining.get(0);
            sttDangKham = active.getSoThuTu();
            tenBenhNhan = active.getBenhNhan() != null ? active.getBenhNhan().getHoTen() : null;
        }

        Long soNguoiCho = entityManager.createQuery(
                        "SELECT COUNT(l) FROM LuotDangKy l " +
                                "WHERE l.lichTruc.maLichTruc = :maLichTruc AND l.trangThai = :tt",
                        Long.class)
                .setParameter("maLichTruc", maLichTruc)
                .setParameter("tt", AppConstants.LUOT_CHO_KHAM)
                .getSingleResult();

        Long tongLuot = entityManager.createQuery(
                        "SELECT COUNT(l) FROM LuotDangKy l WHERE l.lichTruc.maLichTruc = :maLichTruc",
                        Long.class)
                .setParameter("maLichTruc", maLichTruc)
                .getSingleResult();

        return QueueRealtimePayload.builder()
                .maBacSi(maBacSi)
                .maLichTruc(maLichTruc)
                .sttDangKham(sttDangKham)
                .tenBenhNhanDangKham(tenBenhNhan)
                .soNguoiCho(soNguoiCho != null ? soNguoiCho : 0L)
                .tongLuotTrongCa(tongLuot != null ? tongLuot : 0L)
                .eventType(eventType)
                .timestamp(Instant.now().toString())
                .build();
    }
}
