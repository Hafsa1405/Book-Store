package com.example.bookstore.service;

import com.example.bookstore.enums.PaymentMethod;

import java.math.BigDecimal;

public interface Payment {

    PaymentMethod getPaymentMethod();

    boolean pay(
            BigDecimal amount,
            String idempotencyKey
    );
}