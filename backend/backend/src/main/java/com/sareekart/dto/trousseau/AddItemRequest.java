package com.sareekart.dto.trousseau;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AddItemRequest {

    @NotNull(message = "productId is required")
    private Long productId;

    @Min(1)
    private Integer quantity = 1;

    private String notes;
}
