
package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class UpiPaymentStrategyTest {

    private static final String IDEMPOTENCY_KEY = "upi-payment-test-key";

    private final UpiPaymentStrategy payment = new UpiPaymentStrategy();

    @Test
    void identifiesUpiMethod() {

        assertEquals(
                PaymentMethod.UPI,
                payment.getPaymentMethod()
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"10.50", "0", "-1"})
    void simulatedPaymentReturnsSuccessForAnyAmount(String amount) {

        BigDecimal paymentAmount = amount == null
                ? null
                : new BigDecimal(amount);

        assertTrue(
                payment.pay(paymentAmount, IDEMPOTENCY_KEY)
        );
    }
}