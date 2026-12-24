package com.example.bookstore.service;

import com.example.bookstore.enums.PaymentMethod;

import java.math.BigDecimal;

public interface PaymentStrategy {

    PaymentMethod getPaymentMethod();

    boolean pay(
            BigDecimal amount,
            String idempotencyKey
    );
}