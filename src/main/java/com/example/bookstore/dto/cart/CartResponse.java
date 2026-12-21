package com.example.bookstore.dto.cart;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(

        @Schema(
                description = "The unique identifier of the cart"
        )
        Long cartId,
        @Schema(
                description = "List of items in the cart"
        )
        List<CartItemResponse> items,
        @Schema(
                description = "The total number of items in the cart"
        )
        Integer totalItems,
        @Schema(
                description = "The total amount of the cart"
        )
        BigDecimal totalAmount

) {}