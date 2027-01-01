package com.ehealthcare.ehealthcare.controller.admin;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Chỉ bật liên kết M13 khi controller của TV3 có mặt, tránh chiếm route khi ghép nhánh. */
@Component
public class StaffNavigation {
    private final ObjectProvider<RequestMappingHandlerMapping> mappings;

    public StaffNavigation(@Qualifier("requestMappingHandlerMapping") ObjectProvider<RequestMappingHandlerMapping> mappings) {
        this.mappings = mappings;
    }

    public boolean statisticsAvailable() {
        return mappings.getObject().getHandlerMethods().keySet().stream()
                .anyMatch(mapping -> mapping.getPatternValues().contains("/admin/statistics"));
    }
}
