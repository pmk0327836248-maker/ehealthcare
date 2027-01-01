package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClinicWorkspaceDto {

    private String maBacSi;
    private String tenBacSiDayDu;
    private String maChuyenKhoa;
    private String tenChuyenKhoa;
    private String maPhongKham;

    private boolean hasActiveSchedule;
    private Integer maLichTruc;
    private String tenCaTruc;
    private String ngayTrucDisplay;
    private String scheduleStatusMessage;

    private long soNguoiCho;
    private ClinicQueueItemDto currentPatient;
    private PatientBm2SummaryDto currentPatientBm2;
    private PhieuKhamBm4Dto currentPhieuKham;
    @Builder.Default
    private List<ClinicQueueItemDto> queueItems = new ArrayList<>();
}
