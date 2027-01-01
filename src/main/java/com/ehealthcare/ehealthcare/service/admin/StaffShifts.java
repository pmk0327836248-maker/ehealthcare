package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.CaTruc;
import com.ehealthcare.ehealthcare.repository.CaTrucRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;
import static com.ehealthcare.ehealthcare.common.AppConstants.CA_DANG_AP_DUNG;

@Component("staffShifts")
@RequiredArgsConstructor
public class StaffShifts {
    private final CaTrucRepository shifts;

    public List<CaTruc> applicable() {
        return shifts.findAll(Sort.by("gioBatDau", "thuTu")).stream()
                .filter(c -> CA_DANG_AP_DUNG.equals(c.getTrangThai())).toList();
    }

    public CaTruc current() {
        LocalDateTime now = LocalDateTime.now();
        return applicable().stream().filter(c -> DutyTimes.active(c, now)).findFirst().orElse(null);
    }
}
