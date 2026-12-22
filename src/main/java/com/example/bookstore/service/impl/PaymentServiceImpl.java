package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.Payment;
import com.example.bookstore.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final List<Payment> paymentStrategies;

    @Override
    public boolean processPayment(
            PaymentMethod paymentMethod,
            BigDecimal amount,
            String idempotencyKey) {

        Payment payment = paymentStrategies.stream()
                .filter(strategy ->
                        strategy.getPaymentMethod() == paymentMethod)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported payment method: " + paymentMethod
                ));

        try {
            return payment.pay(amount, idempotencyKey);
        } catch (RuntimeException exception) {
            log.error(
                    "Payment processing failed for method: {}",
                    paymentMethod,
                    exception
            );
            return false;
        }
    }
}