package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NextPatientCallResponse {

    private boolean success;
    private boolean requiresConfirmation;
    private boolean queueEmpty;
    private String message;
    private ClinicWorkspaceDto workspace;
}
