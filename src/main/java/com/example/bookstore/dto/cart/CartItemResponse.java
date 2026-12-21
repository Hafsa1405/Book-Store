package com.example.bookstore.dto.cart;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record CartItemResponse(

        @Schema(
                description = "The unique identifier of the cart item"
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
                description = "The author of the book"
        )
        String author,
        @Schema(
                description = "The price of the book"
        )
        BigDecimal price,
        @Schema(
                description = "The quantity of the book in the cart"
        )
        Integer quantity,
        @Schema(
                description = "The subtotal price of the book in the cart"
        )
        BigDecimal subtotal

) {}