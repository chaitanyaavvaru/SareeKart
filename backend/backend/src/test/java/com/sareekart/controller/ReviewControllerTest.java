package com.sareekart.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sareekart.dto.review.ProductRatingSummary;
import com.sareekart.dto.review.ReviewRequest;
import com.sareekart.dto.review.ReviewResponse;
import com.sareekart.service.ReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReviewControllerTest {

    @Mock
    private ReviewService reviewService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        ReviewController controller = new ReviewController(reviewService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    @DisplayName("GET /products/{id}/reviews returns list of review responses")
    void getProductReviews_success() throws Exception {
        ReviewResponse res = ReviewResponse.builder()
                .id(1L)
                .productId(100L)
                .productName("Banarasi Saree")
                .userName("Ananya Roy")
                .rating(5)
                .comment("Magnificent silk texture!")
                .verifiedPurchase(true)
                .approved(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(reviewService.getReviewsForProduct(100L)).thenReturn(List.of(res));

        mockMvc.perform(get("/products/100/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].userName").value("Ananya Roy"))
                .andExpect(jsonPath("$.data[0].rating").value(5))
                .andExpect(jsonPath("$.data[0].verifiedPurchase").value(true));
    }

    @Test
    @DisplayName("GET /products/{id}/reviews/summary returns aggregate rating and star distribution")
    void getProductRatingSummary_success() throws Exception {
        ProductRatingSummary summary = ProductRatingSummary.builder()
                .productId(100L)
                .averageRating(4.9)
                .totalReviews(10L)
                .distribution(Map.of(5, 9L, 4, 1L, 3, 0L, 2, 0L, 1, 0L))
                .build();

        when(reviewService.getProductRatingSummary(100L)).thenReturn(summary);

        mockMvc.perform(get("/products/100/reviews/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.averageRating").value(4.9))
                .andExpect(jsonPath("$.data.totalReviews").value(10));
    }
}
