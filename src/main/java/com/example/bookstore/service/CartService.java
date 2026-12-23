package com.example.bookstore.service;

import com.example.bookstore.dto.cart.AddCartItemRequest;
import com.example.bookstore.dto.cart.CartResponse;
import com.example.bookstore.dto.cart.UpdateCartItemRequest;
import com.example.bookstore.entity.User;

public interface CartService {

    CartResponse getCart();

    CartResponse addItem(AddCartItemRequest request);

    CartResponse updateItem(
            Long bookId,
            UpdateCartItemRequest request
    );

    CartResponse removeItem(Long bookId);

    void createCartForUser(User user);
}