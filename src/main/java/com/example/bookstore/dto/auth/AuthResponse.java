package com.example.bookstore.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record AuthResponse(
        @Schema(
                description = "Details of the authenticated user"
        )
        UserResponse user,

        @Schema(
                description = "Message describing the authentication result",
                example = "Login successful"
        )
        String message
) {}
