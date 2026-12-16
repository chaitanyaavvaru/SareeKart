package com.sareekart.dto.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReturnDecisionRequest {

    @NotNull(message = "Approval status is required")
    private Boolean approved;

    @Size(max = 1000)
    private String adminNotes;
}
