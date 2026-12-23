package com.example.bookstore.service;

import com.example.bookstore.entity.IdempotencyRecord;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;

public interface IdempotencyRecordService {

    Long reserveKey(
            User user,
            String idempotencyKey,
            String requestHash
    );

    IdempotencyRecord findRecord(
            User user,
            String idempotencyKey
    );

    void markCompleted(Long recordId, Order order);

    void markFailed(Long recordId);

    void associateOrder(Long recordId, Order order);
}