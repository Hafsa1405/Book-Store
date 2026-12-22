package com.example.bookstore.service;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;

import java.util.List;

public interface OrderService {

    OrderResponse checkout(
            String idempotencyKey,
            CheckoutRequest request
    );

    List<OrderResponse> getOrderHistory();

    void cancelOrder(Long orderId);
}