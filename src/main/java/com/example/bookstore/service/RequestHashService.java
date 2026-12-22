package com.example.bookstore.service;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.entity.Cart;

public interface RequestHashService {

    String generateHash(CheckoutRequest request, Cart cart);
}