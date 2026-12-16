package com.sareekart.dto.trousseau;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class CartConversionRequest {

    @NotEmpty(message = "At least one itemId must be selected")
    private List<Long> itemIds;
}
