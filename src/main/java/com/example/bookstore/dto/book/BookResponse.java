package com.example.bookstore.dto.book;

import com.example.bookstore.enums.BookGenre;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

public record BookResponse(
        @Schema(
                description = "The unique identifier of the book"
        )
        Long id,
        @Schema(
                description = "The title of the book"
        )
        String title,
        @Schema(
                description = "The author of the book"
        )
        String author,
        @Schema(
                description = "The price of the book"
        )
        BigDecimal price,
        @Schema(
                description = "The available quantity of the book"
        )
        Integer availableQuantity,
        @Schema(
                description = "The genre of the book"
        )
        BookGenre genre
) {
}