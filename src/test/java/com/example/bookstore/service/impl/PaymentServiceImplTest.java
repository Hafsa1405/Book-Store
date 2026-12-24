
package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.PaymentStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceImplTest {

    private static final String IDEMPOTENCY_KEY = "test-payment-key";

    @Test
    void selectsMatchingStrategyAndReturnsItsResult() {

        PaymentStrategy card = mock(PaymentStrategy.class);
        PaymentStrategy upi = mock(PaymentStrategy.class);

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

        PaymentStrategy first = mock(PaymentStrategy.class);
        PaymentStrategy second = mock(PaymentStrategy.class);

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

        PaymentStrategy cardPaymentStrategy = mock(PaymentStrategy.class);

        when(cardPaymentStrategy.getPaymentMethod())
                .thenReturn(PaymentMethod.CARD);

        when(cardPaymentStrategy.pay(BigDecimal.ONE, IDEMPOTENCY_KEY))
                .thenThrow(new IllegalStateException("payment failure"));

        PaymentServiceImpl service =
                new PaymentServiceImpl(List.of(cardPaymentStrategy));

        boolean result = service.processPayment(
                PaymentMethod.CARD,
                BigDecimal.ONE,
                IDEMPOTENCY_KEY
        );

        assertFalse(result);

        verify(cardPaymentStrategy).pay(BigDecimal.ONE, IDEMPOTENCY_KEY);
    }

    @Test
    void passesAmountAndIdempotencyKeyToStrategyWithoutChangingThem() {

        PaymentStrategy card = mock(PaymentStrategy.class);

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
