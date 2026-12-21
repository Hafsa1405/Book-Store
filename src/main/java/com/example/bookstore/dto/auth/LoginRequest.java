package com.example.bookstore.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Please provide a valid email")
        @Schema(
                description = "The email address of the user"
        )
        String email,

        @NotBlank(message = "Password is required")
        @Schema(
                description = "The password of the user"
        )
        String password

) {}