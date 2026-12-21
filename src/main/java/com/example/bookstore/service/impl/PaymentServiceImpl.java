package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.Payment;
import com.example.bookstore.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final List<Payment> paymentStrategies;

    @Override
    public boolean processPayment(
            PaymentMethod paymentMethod,
            BigDecimal amount) {
        Payment payment = paymentStrategies.stream()
                .filter(strategy ->
                        strategy.getPaymentMethod() == paymentMethod)
                .findFirst()
                .orElseThrow(() -> {
                    log.warn("Unsupported payment method: {}", paymentMethod);
                    return new IllegalArgumentException(
                            "Unsupported payment method: " + paymentMethod
                    );
                });

        log.debug("Executing payment strategy: {}", paymentMethod);

        try {
            return payment.pay(amount);

        } catch (RuntimeException ex) {
            log.error("Unexpected error during payment execution. Method: {}",
                    paymentMethod, ex);
            throw ex;
        }
    }
}