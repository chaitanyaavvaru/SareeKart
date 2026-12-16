package com.sareekart.service;

import com.sareekart.dto.order.OrderResponse;
import com.sareekart.dto.order.ReturnDecisionRequest;
import com.sareekart.dto.order.ReturnRequestPayload;
import com.sareekart.dto.order.ShipmentTrackingRequest;
import com.sareekart.entity.Order;
import com.sareekart.entity.User;
import com.sareekart.entity.enums.OrderStatus;
import com.sareekart.entity.enums.PaymentMethod;
import com.sareekart.entity.enums.PaymentStatus;
import com.sareekart.entity.enums.ReturnStatus;
import com.sareekart.exception.BadRequestException;
import com.sareekart.repository.AddressRepository;
import com.sareekart.repository.CartItemRepository;
import com.sareekart.repository.OrderRepository;
import com.sareekart.repository.PaymentRepository;
import com.sareekart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.lang.NonNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderTrackingAndReturnTest {

    @SuppressWarnings("null")
    @NonNull
    private static Order anyOrder() {
        return any(Order.class);
    }

    @Mock private OrderRepository orderRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private AddressRepository addressRepository;
    @Mock private UserRepository userRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private InventoryService inventoryService;
    @Mock private CouponService couponService;

    private OrderService orderService;
    private User testUser;
    private Order testOrder;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository,
                cartItemRepository,
                addressRepository,
                userRepository,
                paymentRepository,
                inventoryService,
                couponService
        );

        testUser = new User();
        testUser.setId(5L);
        testUser.setEmail("customer@sareekart.com");
        testUser.setFirstName("Shreya");
        testUser.setLastName("Ghoshal");

        testOrder = new Order();
        testOrder.setId(101L);
        testOrder.setOrderNumber("ORD-2026-101");
        testOrder.setUser(testUser);
        testOrder.setStatus(OrderStatus.PROCESSING);
        testOrder.setPaymentMethod(PaymentMethod.RAZORPAY);
        testOrder.setPaymentStatus(PaymentStatus.PAID);
        testOrder.setTotalAmount(BigDecimal.valueOf(8500));
        testOrder.setShippingAddressJson("{\"fullName\":\"Shreya Ghoshal\",\"phone\":\"9876543210\",\"streetAddress\":\"MG Road\",\"city\":\"Bangalore\",\"state\":\"Karnataka\",\"pincode\":\"560001\"}");
    }

    @Test
    @DisplayName("updateShipmentTracking sets courier info and moves order status to SHIPPED")
    void updateShipmentTracking_success() {
        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(anyOrder())).thenAnswer(inv -> inv.getArgument(0));

        ShipmentTrackingRequest req = ShipmentTrackingRequest.builder()
                .courierName("BlueDart")
                .trackingNumber("BD-889977")
                .trackingUrl("https://bluedart.com/track/BD-889977")
                .build();

        OrderResponse res = orderService.updateShipmentTracking(101L, req);

        assertThat(res.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(res.getCourierName()).isEqualTo("BlueDart");
        assertThat(res.getTrackingNumber()).isEqualTo("BD-889977");
        assertThat(res.getTrackingUrl()).isEqualTo("https://bluedart.com/track/BD-889977");
        assertThat(res.getShippedAt()).isNotNull();
    }

    @Test
    @DisplayName("requestReturn succeeds when order is DELIVERED within 7 days")
    void requestReturn_success() {
        testOrder.setStatus(OrderStatus.DELIVERED);
        testOrder.setDeliveredAt(LocalDateTime.now().minusDays(2));
        testOrder.setReturnStatus(ReturnStatus.NONE);

        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(anyOrder())).thenAnswer(inv -> inv.getArgument(0));

        ReturnRequestPayload payload = ReturnRequestPayload.builder()
                .reason("COLOR_MISMATCH")
                .comment("Color appears lighter than in studio photos")
                .build();

        OrderResponse res = orderService.requestReturn("customer@sareekart.com", 101L, payload);

        assertThat(res.getReturnStatus()).isEqualTo(ReturnStatus.REQUESTED);
        assertThat(res.getReturnReason()).isEqualTo("COLOR_MISMATCH");
        assertThat(res.getReturnComment()).isEqualTo("Color appears lighter than in studio photos");
        assertThat(res.getReturnRequestedAt()).isNotNull();
    }

    @Test
    @DisplayName("requestReturn throws BadRequestException when order is not DELIVERED")
    void requestReturn_failsWhenNotDelivered() {
        testOrder.setStatus(OrderStatus.PROCESSING);

        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));

        ReturnRequestPayload payload = ReturnRequestPayload.builder()
                .reason("DEFECTIVE")
                .build();

        assertThatThrownBy(() -> orderService.requestReturn("customer@sareekart.com", 101L, payload))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not eligible for return");
    }

    @Test
    @DisplayName("requestReturn throws BadRequestException when delivered more than 7 days ago")
    void requestReturn_failsWhenExpired() {
        testOrder.setStatus(OrderStatus.DELIVERED);
        testOrder.setDeliveredAt(LocalDateTime.now().minusDays(10));

        when(userRepository.findByEmail("customer@sareekart.com")).thenReturn(Optional.of(testUser));
        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));

        ReturnRequestPayload payload = ReturnRequestPayload.builder()
                .reason("FABRIC_QUALITY")
                .build();

        assertThatThrownBy(() -> orderService.requestReturn("customer@sareekart.com", 101L, payload))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not eligible for return");
    }

    @Test
    @DisplayName("decideReturn approves return request with admin notes")
    void decideReturn_approve() {
        testOrder.setStatus(OrderStatus.DELIVERED);
        testOrder.setReturnStatus(ReturnStatus.REQUESTED);
        testOrder.setReturnRequestedAt(LocalDateTime.now().minusHours(4));

        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(anyOrder())).thenAnswer(inv -> inv.getArgument(0));

        ReturnDecisionRequest decision = ReturnDecisionRequest.builder()
                .approved(true)
                .adminNotes("Courier pickup arranged for tomorrow")
                .build();

        OrderResponse res = orderService.decideReturn(101L, decision, "admin@sareekart.com");

        assertThat(res.getReturnStatus()).isEqualTo(ReturnStatus.APPROVED);
        assertThat(res.getReturnAdminNotes()).isEqualTo("Courier pickup arranged for tomorrow");
        assertThat(res.getReturnResolvedAt()).isNotNull();
    }

    @Test
    @DisplayName("decideReturn rejects return request with admin notes")
    void decideReturn_reject() {
        testOrder.setStatus(OrderStatus.DELIVERED);
        testOrder.setReturnStatus(ReturnStatus.REQUESTED);

        when(orderRepository.findById(101L)).thenReturn(Optional.of(testOrder));
        when(orderRepository.save(anyOrder())).thenAnswer(inv -> inv.getArgument(0));

        ReturnDecisionRequest decision = ReturnDecisionRequest.builder()
                .approved(false)
                .adminNotes("Item customized per user request - non returnable")
                .build();

        OrderResponse res = orderService.decideReturn(101L, decision, "admin@sareekart.com");

        assertThat(res.getReturnStatus()).isEqualTo(ReturnStatus.REJECTED);
        assertThat(res.getReturnAdminNotes()).isEqualTo("Item customized per user request - non returnable");
        assertThat(res.getReturnResolvedAt()).isNotNull();
    }
}
