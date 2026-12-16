package com.sareekart.dto.review;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductRatingSummary {
    private Long productId;
    private double averageRating;
    private long totalReviews;
    private Map<Integer, Long> distribution;
}
