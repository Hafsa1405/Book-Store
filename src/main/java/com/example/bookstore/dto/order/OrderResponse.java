package com.example.bookstore.dto.order;

import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        @Schema(
                description = "The unique identifier of the order"
        )
        Long orderId,
        @Schema(
                description = "The total amount of the order"
        )
        BigDecimal totalAmount,
        @Schema(
                description = "The status of the order"
        )
        OrderStatus status,
        @Schema(
                description = "The payment method used for the order"
        )
        PaymentMethod paymentMethod,
        @Schema(
                description = "The date and time when the order was created"
        )
        LocalDateTime createdAt,
        @Schema(
                description = "The list of items in the order"
        )
        List<OrderItemResponse> items
) {
}