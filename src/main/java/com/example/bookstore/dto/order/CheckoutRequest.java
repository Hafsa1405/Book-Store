package com.example.bookstore.dto.order;

import com.example.bookstore.enums.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(

        @NotNull
        @Schema(
                description = "Payment method used for checkout",
                example = "CARD"
        )
        PaymentMethod paymentMethod

) {
}