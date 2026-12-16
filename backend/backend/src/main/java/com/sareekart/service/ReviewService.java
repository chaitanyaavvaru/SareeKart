package com.sareekart.service;

import com.sareekart.dto.review.ProductRatingSummary;
import com.sareekart.dto.review.ReviewRequest;
import com.sareekart.dto.review.ReviewResponse;
import com.sareekart.entity.OrderItem;
import com.sareekart.entity.Product;
import com.sareekart.entity.Review;
import com.sareekart.entity.User;
import com.sareekart.exception.BadRequestException;
import com.sareekart.exception.ResourceNotFoundException;
import com.sareekart.repository.OrderItemRepository;
import com.sareekart.repository.ProductRepository;
import com.sareekart.repository.ReviewRepository;
import com.sareekart.repository.UserRepository;
import com.sareekart.util.NullSafety;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsForProduct(Long productId) {
        Long nonNullProductId = NullSafety.requireNonNull(productId, "productId");
        if (!productRepository.existsById(nonNullProductId)) {
            throw new ResourceNotFoundException("Product", "id", nonNullProductId);
        }
        return reviewRepository.findByProductIdAndApprovedTrueOrderByCreatedAtDesc(nonNullProductId)
                .stream()
                .map(ReviewResponse::from)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> getReviewsForProduct(Long productId, Pageable pageable) {
        Long nonNullProductId = NullSafety.requireNonNull(productId, "productId");
        if (!productRepository.existsById(nonNullProductId)) {
            throw new ResourceNotFoundException("Product", "id", nonNullProductId);
        }
        return reviewRepository.findByProductIdAndApprovedTrue(nonNullProductId, pageable)
                .map(ReviewResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductRatingSummary getProductRatingSummary(Long productId) {
        Long nonNullProductId = NullSafety.requireNonNull(productId, "productId");
        if (!productRepository.existsById(nonNullProductId)) {
            throw new ResourceNotFoundException("Product", "id", nonNullProductId);
        }
        Double avg = reviewRepository.averageRatingByProductId(nonNullProductId);
        long total = reviewRepository.countByProductIdAndApprovedTrue(nonNullProductId);
        List<Object[]> counts = reviewRepository.countReviewsByRatingGrouped(nonNullProductId);

        Map<Integer, Long> distribution = new HashMap<>();
        for (int i = 1; i <= 5; i++) {
            distribution.put(i, 0L);
        }
        for (Object[] row : counts) {
            Integer star = ((Number) row[0]).intValue();
            Long count = ((Number) row[1]).longValue();
            distribution.put(star, count);
        }

        double averageRating = avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0;

        return ProductRatingSummary.builder()
                .productId(productId)
                .averageRating(averageRating)
                .totalReviews(total)
                .distribution(distribution)
                .build();
    }

    @Transactional
    public ReviewResponse submitReview(Long productId, String userEmail, ReviewRequest request) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Long nonNullProductId = NullSafety.requireNonNull(productId, "productId");
        Product product = productRepository.findById(nonNullProductId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", nonNullProductId));

        // Check if user has purchased this product (verified buyer check)
        List<OrderItem> purchasedItems = orderItemRepository.findCompletedItemsByUserAndProduct(user.getId(), productId);
        boolean isVerified = !purchasedItems.isEmpty();
        var order = isVerified ? purchasedItems.get(0).getOrder() : null;

        // Upsert review (one review per user per product)
        Optional<Review> existingOpt = reviewRepository.findByUserIdAndProductId(user.getId(), productId);
        Review review = existingOpt.orElseGet(Review::new);
        review.setUser(user);
        review.setProduct(product);
        if (order != null) {
            review.setOrder(order);
        }
        review.setRating(request.getRating());
        review.setTitle(request.getTitle());
        review.setComment(request.getComment());
        review.setVerifiedPurchase(isVerified);
        review.setApproved(true);

        Review saved = reviewRepository.save(review);
        log.info("Saved review for product={} by user={} (rating={}, verified={})",
                productId, userEmail, request.getRating(), isVerified);

        return ReviewResponse.from(saved);
    }

    @Transactional
    public void deleteReview(Long reviewId, String userEmail, boolean isAdmin) {
        Long nonNullReviewId = NullSafety.requireNonNull(reviewId, "reviewId");
        Review review = reviewRepository.findById(nonNullReviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review", "id", nonNullReviewId));

        if (!isAdmin) {
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));
            if (!review.getUser().getId().equals(user.getId())) {
                throw new BadRequestException("You can only delete your own reviews");
            }
        }

        reviewRepository.delete(NullSafety.requirePresent(review, "Review must not be null"));
        log.info("Deleted review id={} requested by user={} (isAdmin={})", reviewId, userEmail, isAdmin);
    }
}
