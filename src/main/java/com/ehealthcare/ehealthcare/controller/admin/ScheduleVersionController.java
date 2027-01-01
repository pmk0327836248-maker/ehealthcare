package com.ehealthcare.ehealthcare.controller.admin;

import com.ehealthcare.ehealthcare.service.admin.ScheduleUpdates;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ScheduleVersionController {
    private final ScheduleUpdates updates;

    @GetMapping("/kiosk/schedule-version")
    ResponseEntity<String> version() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(updates.version());
    }
}
