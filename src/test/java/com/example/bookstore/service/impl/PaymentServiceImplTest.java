
package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.Payment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceImplTest {

    private static final String IDEMPOTENCY_KEY = "test-payment-key";

    @Test
    void selectsMatchingStrategyAndReturnsItsResult() {

        Payment card = mock(Payment.class);
        Payment upi = mock(Payment.class);

        when(card.getPaymentMethod()).thenReturn(PaymentMethod.CARD);
        when(upi.getPaymentMethod()).thenReturn(PaymentMethod.UPI);

        when(upi.pay(new BigDecimal("10.00"), IDEMPOTENCY_KEY))
                .thenReturn(true, false);

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of(card, upi));

        assertTrue(service.processPayment(
                PaymentMethod.UPI,
                new BigDecimal("10.00"),
                IDEMPOTENCY_KEY
        ));

        assertFalse(service.processPayment(
                PaymentMethod.UPI,
                new BigDecimal("10.00"),
                IDEMPOTENCY_KEY
        ));

        verify(upi, times(2)).pay(
                new BigDecimal("10.00"),
                IDEMPOTENCY_KEY
        );

        verify(card, never()).pay(any(), anyString());
    }

    @Test
    void usesFirstMatchingStrategy() {

        Payment first = mock(Payment.class);
        Payment second = mock(Payment.class);

        when(first.getPaymentMethod()).thenReturn(PaymentMethod.CARD);

        when(first.pay(BigDecimal.ONE, IDEMPOTENCY_KEY))
                .thenReturn(true);

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of(first, second));

        assertTrue(service.processPayment(
                PaymentMethod.CARD,
                BigDecimal.ONE,
                IDEMPOTENCY_KEY
        ));

        verify(first).pay(BigDecimal.ONE, IDEMPOTENCY_KEY);
        verifyNoInteractions(second);
    }

    @Test
    void rejectsUnsupportedAndNullMethods() {

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of());

        assertEquals(
                "Unsupported payment method: CARD",
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.processPayment(
                                PaymentMethod.CARD,
                                BigDecimal.ONE,
                                IDEMPOTENCY_KEY
                        )
                ).getMessage()
        );

        assertEquals(
                "Unsupported payment method: null",
                assertThrows(
                        IllegalArgumentException.class,
                        () -> service.processPayment(
                                null,
                                BigDecimal.ONE,
                                IDEMPOTENCY_KEY
                        )
                ).getMessage()
        );
    }

    @Test
    void returnsFalseWhenStrategyFails() {

        Payment cardPayment = mock(Payment.class);

        when(cardPayment.getPaymentMethod())
                .thenReturn(PaymentMethod.CARD);

        when(cardPayment.pay(BigDecimal.ONE, IDEMPOTENCY_KEY))
                .thenThrow(new IllegalStateException("payment failure"));

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of(cardPayment));

        boolean result = service.processPayment(
                PaymentMethod.CARD,
                BigDecimal.ONE,
                IDEMPOTENCY_KEY
        );

        assertFalse(result);

        verify(cardPayment).pay(BigDecimal.ONE, IDEMPOTENCY_KEY);
    }

    @Test
    void passesAmountAndIdempotencyKeyToStrategyWithoutChangingThem() {

        Payment card = mock(Payment.class);

        when(card.getPaymentMethod()).thenReturn(PaymentMethod.CARD);

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of(card));

        assertFalse(service.processPayment(
                PaymentMethod.CARD,
                null,
                IDEMPOTENCY_KEY
        ));

        verify(card).pay(null, IDEMPOTENCY_KEY);
    }
}
