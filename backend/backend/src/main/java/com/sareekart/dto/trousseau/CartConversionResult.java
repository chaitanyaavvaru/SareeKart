package com.sareekart.dto.trousseau;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class CartConversionResult {
    private int convertedCount;
    private int skippedCount;
    private List<String> skippedReasons;
    private BigDecimal totalPrice;
}
