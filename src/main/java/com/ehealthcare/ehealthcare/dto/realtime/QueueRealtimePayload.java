package com.ehealthcare.ehealthcare.dto.realtime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Bản tin đồng bộ hàng đợi thời gian thực phát qua kênh {@code /topic/queue/{maBacSi}}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QueueRealtimePayload {

    public static final String EVENT_REGISTERED = "REGISTERED";
    public static final String EVENT_CALLED_NEXT = "CALLED_NEXT";
    public static final String EVENT_MARKED_ABSENT = "MARKED_ABSENT";
    public static final String EVENT_QUEUE_EMPTY = "QUEUE_EMPTY";
    public static final String EVENT_EXAM_SAVED = "EXAM_SAVED";

    private String maBacSi;
    private Integer maLichTruc;
    /** {@code null} khi chưa có bệnh nhân đang khám hoặc hàng đợi đã kết thúc (Flowchart 4 - Alt 3a). */
    private Integer sttDangKham;
    private String tenBenhNhanDangKham;
    private long soNguoiCho;
    private long tongLuotTrongCa;
    private String eventType;
    @Builder.Default
    private String timestamp = Instant.now().toString();
}
