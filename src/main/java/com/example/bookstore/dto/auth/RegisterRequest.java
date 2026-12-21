package com.example.bookstore.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank(message = "Name is required")
        @Schema(
                description = "The name of the user"
        )
        String name,

        @NotBlank(message = "Email is required")
        @Email(message = "Please provide a valid email")
        @Schema(
                description = "The email of the user"
        )
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must contain at least 8 characters")
        @Schema(
                description = "The password of the user"
        )
        String password

) {}