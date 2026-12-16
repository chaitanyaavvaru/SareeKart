package com.sareekart.dto.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentTrackingRequest {

    @NotBlank(message = "Courier name is required")
    @Size(max = 100)
    private String courierName;

    @NotBlank(message = "Tracking number is required")
    @Size(max = 100)
    private String trackingNumber;

    @Size(max = 500)
    private String trackingUrl;
}
