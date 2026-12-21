package com.example.bookstore.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record UserResponse(
        @Schema(
                description = "The unique identifier of the user"
        )
        Long id,
        @Schema(
                description = "The name of the user"
        )
        String name,
        @Schema(
                description = "The email of the user"
        )
        String email
) {}