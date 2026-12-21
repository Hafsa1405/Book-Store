package com.example.bookstore.dto.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(

        @NotNull(message = "Book ID is required")
        @Schema(
                description = "The ID of the book to be added to the cart"
        )
        Long bookId,

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Schema(
                description = "The quantity of the book to be added to the cart"
        )
        Integer quantity

) {}