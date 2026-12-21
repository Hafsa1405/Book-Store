package com.example.bookstore.dto.book;

import com.example.bookstore.enums.BookGenre;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BookRequest(

        @NotBlank(message = "Title is required")
        @Schema(
                description = "The title of the book",
                example = "The Great Gatsby"
        )
        String title,

        @NotBlank(message = "Author is required")
        @Schema(
                description = "The author of the book",
                example = "F. Scott Fitzgerald"
        )
        String author,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than 0")
        @Schema(
                description = "The price of the book",
                example = "19.99"
        )
        BigDecimal price,

        @NotNull(message = "Available quantity is required")
        @Min(value = 0, message = "Available quantity cannot be negative")
        @Schema(
                description = "The available quantity of the book",
                example = "100"
        )
        Integer availableQuantity,

        @NotNull(message = "Genre is required")
        @Schema(
                description = "The genre of the book",
                example = "FICTION"
        )
        BookGenre genre

) {
}