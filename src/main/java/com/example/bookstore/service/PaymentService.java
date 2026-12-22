package com.example.bookstore.service;

import com.example.bookstore.enums.PaymentMethod;

import java.math.BigDecimal;

public interface PaymentService {

    boolean processPayment(
            PaymentMethod paymentMethod,
            BigDecimal amount,
            String idempotencyKey
    );
}