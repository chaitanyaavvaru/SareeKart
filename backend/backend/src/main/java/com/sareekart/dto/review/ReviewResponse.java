package com.sareekart.dto.review;

import com.sareekart.entity.Review;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewResponse {
    private Long id;
    private Long productId;
    private String productName;
    private Long userId;
    private String userName;
    private Integer rating;
    private String title;
    private String comment;
    private boolean verifiedPurchase;
    private boolean approved;
    private LocalDateTime createdAt;

    public static ReviewResponse from(Review review) {
        if (review == null) return null;
        String userName = review.getUser() != null ? review.getUser().getFullName() : "Customer";
        if (userName == null || userName.isBlank()) {
            userName = review.getUser() != null ? review.getUser().getEmail() : "Customer";
        }
        return ReviewResponse.builder()
                .id(review.getId())
                .productId(review.getProduct() != null ? review.getProduct().getId() : null)
                .productName(review.getProduct() != null ? review.getProduct().getName() : null)
                .userId(review.getUser() != null ? review.getUser().getId() : null)
                .userName(userName)
                .rating(review.getRating())
                .title(review.getTitle())
                .comment(review.getComment())
                .verifiedPurchase(Boolean.TRUE.equals(review.getVerifiedPurchase()))
                .approved(Boolean.TRUE.equals(review.getApproved()))
                .createdAt(review.getCreatedAt())
                .build();
    }
}
