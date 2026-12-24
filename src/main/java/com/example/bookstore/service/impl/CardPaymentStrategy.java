package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.PaymentStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Slf4j
@Component
public class CardPaymentStrategy implements PaymentStrategy {

    @Override
    public PaymentMethod getPaymentMethod() {
        return PaymentMethod.CARD;
    }

    @Override
    public boolean pay(
            BigDecimal amount,
            String idempotencyKey) {
        log.info("Processing card payment. Amount: {}", amount);

        // Simulated payment. A real provider integration
        // must send the idempotency key to the payment provider.
        return true;
    }
}