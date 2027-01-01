package com.ehealthcare.ehealthcare.dto.clinic;

import com.ehealthcare.ehealthcare.dto.patient.HealthRecordItemDto;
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
public class MedicalHistoryResponseDto {

    private PatientBm2SummaryDto patientInfo;
    @Builder.Default
    private List<PhieuKhamBm4Dto> pastExams = new ArrayList<>();
    @Builder.Default
    private List<HealthRecordItemDto> healthTrends = new ArrayList<>();
    private String weightTrendSummary;
    private String heightTrendSummary;
    private String heartRateTrendSummary;
    private String yearRangeLabel;
}
