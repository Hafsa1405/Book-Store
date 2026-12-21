package com.example.bookstore.service.impl;

import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.service.Payment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Slf4j
@Component
public class CardPayment implements Payment {

    @Override
    public PaymentMethod getPaymentMethod() {
        return PaymentMethod.CARD;
    }

    @Override
    public boolean pay(BigDecimal amount) {
        log.info("Processing card payment: " + amount);
        // Simulating successful payment
        return true;
    }
}