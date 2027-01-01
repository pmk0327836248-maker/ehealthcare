package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class SavePhieuKhamRequest {

    private Integer maLuotDK;
    private String trieuChung;
    private String chanDoan;
    private boolean khongCoDon;
    private List<PrescriptionItemRequest> chiTietDonThuoc = new ArrayList<>();
}
