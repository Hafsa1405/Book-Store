package com.example.bookstore.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record OrderItemResponse(
        @Schema(
                description = "The unique identifier of the order item"
        )
        Long id,
        @Schema(
                description = "The unique identifier of the book"
        )
        Long bookId,
        @Schema(
                description = "The title of the book"
        )
        String bookTitle,
        @Schema(
                description = "The price of the book"
        )
        BigDecimal price,
        @Schema(
                description = "The quantity of the book"
        )
        Integer quantity,
        @Schema(
                description = "The subtotal amount for the order item"
        )
        BigDecimal subtotal
) {
}