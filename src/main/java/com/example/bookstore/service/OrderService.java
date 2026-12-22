package com.example.bookstore.service;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    OrderResponse checkout(
            String idempotencyKey,
            CheckoutRequest request
    );

    Page<OrderResponse> getOrderHistory(Pageable pageable);

    void cancelOrder(Long orderId);
}