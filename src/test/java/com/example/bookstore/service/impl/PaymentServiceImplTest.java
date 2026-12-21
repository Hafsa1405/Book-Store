package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.Payment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentServiceImplTest {
    @Test
    void selectsMatchingStrategyAndReturnsItsResult() {
        Payment card = mock(Payment.class);
        Payment upi = mock(Payment.class);
        when(card.getPaymentMethod()).thenReturn(PaymentMethod.CARD);
        when(upi.getPaymentMethod()).thenReturn(PaymentMethod.UPI);
        when(upi.pay(new BigDecimal("10.00"))).thenReturn(true, false);
        PaymentServiceImpl service = new PaymentServiceImpl(List.of(card, upi));

        assertTrue(service.processPayment(PaymentMethod.UPI, new BigDecimal("10.00")));
        assertFalse(service.processPayment(PaymentMethod.UPI, new BigDecimal("10.00")));
        verify(upi, times(2)).pay(new BigDecimal("10.00"));
        verify(card, never()).pay(any());
    }

    @Test
    void usesFirstMatchingStrategy() {
        Payment first = mock(Payment.class);
        Payment second = mock(Payment.class);
        when(first.getPaymentMethod()).thenReturn(PaymentMethod.CARD);
        when(first.pay(BigDecimal.ONE)).thenReturn(true);
        PaymentServiceImpl service = new PaymentServiceImpl(List.of(first, second));

        assertTrue(service.processPayment(PaymentMethod.CARD, BigDecimal.ONE));
        verifyNoInteractions(second);
    }

    @Test
    void rejectsUnsupportedAndNullMethods() {
        PaymentServiceImpl service = new PaymentServiceImpl(List.of());
        assertEquals("Unsupported payment method: CARD",
                assertThrows(IllegalArgumentException.class,
                        () -> service.processPayment(PaymentMethod.CARD, BigDecimal.ONE)).getMessage());
        assertEquals("Unsupported payment method: null",
                assertThrows(IllegalArgumentException.class,
                        () -> service.processPayment(null, BigDecimal.ONE)).getMessage());
    }

    @Test
    void propagatesStrategyFailure() {
        Payment card = mock(Payment.class);
        IllegalStateException failure = new IllegalStateException("payment failure");
        when(card.getPaymentMethod()).thenReturn(PaymentMethod.CARD);
        when(card.pay(BigDecimal.ONE)).thenThrow(failure);
        PaymentServiceImpl service = new PaymentServiceImpl(List.of(card));
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> service.processPayment(PaymentMethod.CARD, BigDecimal.ONE)));
    }

    @Test
    void passesAmountToStrategyWithoutChangingIt() {
        Payment card = mock(Payment.class);
        when(card.getPaymentMethod()).thenReturn(PaymentMethod.CARD);
        PaymentServiceImpl service = new PaymentServiceImpl(List.of(card));
        assertFalse(service.processPayment(PaymentMethod.CARD, null));
        verify(card).pay(null);
    }
}