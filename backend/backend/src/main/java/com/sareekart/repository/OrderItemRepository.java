package com.sareekart.repository;

import com.sareekart.entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrderId(Long orderId);

    @Query("SELECT oi FROM OrderItem oi WHERE oi.order.user.id = :userId AND oi.product.id = :productId AND oi.order.status NOT IN (com.sareekart.entity.enums.OrderStatus.CANCELLED, com.sareekart.entity.enums.OrderStatus.PENDING)")
    List<OrderItem> findCompletedItemsByUserAndProduct(@Param("userId") Long userId, @Param("productId") Long productId);
}
