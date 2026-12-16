package com.sareekart.service;

import com.sareekart.dto.review.ProductRatingSummary;
import com.sareekart.dto.review.ReviewRequest;
import com.sareekart.dto.review.ReviewResponse;
import com.sareekart.entity.Order;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.lang.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock private ReviewRepository reviewRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderItemRepository orderItemRepository;

    private ReviewService reviewService;

    private User testUser;
    private Product testProduct;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(reviewRepository, productRepository, userRepository, orderItemRepository);

        testUser = new User();
        testUser.setId(10L);
        testUser.setEmail("customer@sareekart.com");
        testUser.setFirstName("Priya");
        testUser.setLastName("Sharma");

        testProduct = new Product();
        testProduct.setId(100L);
        testProduct.setName("Kanjivaram Silk Saree");
    }

    @Test
    @DisplayName("getReviewsForProduct returns mapped responses in descending order")
    void getReviewsForProduct_success() {
        when(productRepository.existsById(100L)).thenReturn(true);

        Review r1 = new Review();
        r1.setId(1L);
        r1.setUser(testUser);
        r1.setProduct(testProduct);
        r1.setRating(5);
        r1.setComment("Exquisite zari work!");
        r1.setVerifiedPurchase(true);
        r1.setApproved(true);

        when(reviewRepository.findByProductIdAndApprovedTrueOrderByCreatedAtDesc(100L))
                .thenReturn(List.of(r1));

        List<ReviewResponse> result = reviewService.getReviewsForProduct(100L);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserName()).isEqualTo("Priya Sharma");
        assertThat(result.get(0).getRating()).isEqualTo(5);
        assertThat(result.get(0).isVerifiedPurchase()).isTrue();
    }

    @Test
    @DisplayName("getReviewsForProduct throws when product does not exist")
    void getReviewsForProduct_notFound() {
        when(productRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.getReviewsForProduct(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("getProductRatingSummary aggregates average and star breakdown accurately")
    void getProductRatingSummary_success() {
        when(productRepository.existsById(100L)).thenReturn(true);
        when(reviewRepository.averageRatingByProductId(100L)).thenReturn(4.6666);
        when(reviewRepository.countByProductIdAndApprovedTrue(100L)).thenReturn(3L);

        List<Object[]> counts = new ArrayList<>();
        counts.add(new Object[]{5, 2L});
        counts.add(new Object[]{4, 1L});
        when(reviewRepository.countReviewsByRatingGrouped(100L)).thenReturn(counts);

        ProductRatingSummary summary = reviewService.getProductRatingSummary(100L);
        assertThat(summary.getProductId()).isEqualTo(100L);
        assertThat(summary.getAverageRating()).isEqualTo(4.7);
        assertThat(summary.getTotalReviews()).isEqualTo(3L);
        assertThat(summary.getDistribution().get(5)).isEqualTo(2L);
        assertThat(summary.getDistribution().get(4)).isEqualTo(1L);
        assertThat(summary.getDistribution().get(3)).isEqualTo(0L);
    }

    @SuppressWarnings("null")
    @NonNull
    private static Review anyReview() {
        return any(Review.class);
    }

    @Test
    @DisplayName("submitReview sets verifiedPurchase=true when customer has completed purchase")
    void submitReview_verifiedBuyer() {
        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(productRepository.findById(100L)).thenReturn(Optional.of(testProduct));

        Order order = new Order();
        order.setId(500L);
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(testProduct);

        when(orderItemRepository.findCompletedItemsByUserAndProduct(10L, 100L)).thenReturn(List.of(item));
        when(reviewRepository.findByUserIdAndProductId(10L, 100L)).thenReturn(Optional.empty());
        when(reviewRepository.save(anyReview())).thenAnswer(invocation -> {
            Review r = invocation.getArgument(0);
            r.setId(1L);
            return r;
        });

        ReviewRequest request = ReviewRequest.builder()
                .rating(5)
                .title("Pure Perfection")
                .comment("Authentic weave, soft feel.")
                .build();

        ReviewResponse response = reviewService.submitReview(100L, "customer@sareekart.com", request);
        assertThat(response.isVerifiedPurchase()).isTrue();
        assertThat(response.getRating()).isEqualTo(5);
        assertThat(response.getComment()).isEqualTo("Authentic weave, soft feel.");
    }

    @Test
    @DisplayName("submitReview upserts existing user review")
    void submitReview_upsertExisting() {
        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(productRepository.findById(100L)).thenReturn(Optional.of(testProduct));
        when(orderItemRepository.findCompletedItemsByUserAndProduct(10L, 100L)).thenReturn(List.of());

        Review existing = new Review();
        existing.setId(77L);
        existing.setUser(testUser);
        existing.setProduct(testProduct);
        existing.setRating(3);
        existing.setComment("Average");

        when(reviewRepository.findByUserIdAndProductId(10L, 100L)).thenReturn(Optional.of(existing));
        when(reviewRepository.save(anyReview())).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewRequest request = ReviewRequest.builder()
                .rating(5)
                .title("Changed my mind")
                .comment("Wore it for the event, looked stunning!")
                .build();

        ReviewResponse response = reviewService.submitReview(100L, "customer@sareekart.com", request);
        assertThat(response.getId()).isEqualTo(77L);
        assertThat(response.getRating()).isEqualTo(5);
        assertThat(response.getComment()).isEqualTo("Wore it for the event, looked stunning!");
    }

    @Test
    @DisplayName("deleteReview succeeds for review owner")
    void deleteReview_byOwner() {
        Review review = new Review();
        review.setId(1L);
        review.setUser(testUser);

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));

        reviewService.deleteReview(1L, "customer@sareekart.com", false);
        verify(reviewRepository).delete(review);
    }

    @Test
    @DisplayName("deleteReview throws BadRequestException when unauthorized non-owner attempts delete")
    void deleteReview_unauthorized() {
        User otherUser = new User();
        otherUser.setId(99L);
        otherUser.setEmail("other@sareekart.com");

        Review review = new Review();
        review.setId(1L);
        review.setUser(testUser); // owned by user 10

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));
        when(userRepository.findByEmail("other@sareekart.com")).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> reviewService.deleteReview(1L, "other@sareekart.com", false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only delete your own reviews");
    }

    @Test
    @DisplayName("deleteReview succeeds for admin on any review")
    void deleteReview_byAdmin() {
        Review review = new Review();
        review.setId(1L);
        review.setUser(testUser);

        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review));

        reviewService.deleteReview(1L, "admin@sareekart.com", true);
        verify(reviewRepository).delete(review);
    }
}
