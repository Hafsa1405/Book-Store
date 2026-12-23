package com.example.bookstore.service.impl;

import com.example.bookstore.entity.IdempotencyRecord;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.IdempotencyStatus;
import com.example.bookstore.repo.IdempotencyRecordJpaRepository;
import com.example.bookstore.service.IdempotencyRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IdempotencyRecordServiceImpl
        implements IdempotencyRecordService {

    private final IdempotencyRecordJpaRepository
            idempotencyRecordJpaRepository;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long reserveKey(
            User user,
            String idempotencyKey,
            String requestHash) {

        IdempotencyRecord record = IdempotencyRecord.builder()
                .user(user)
                .idempotencyKey(idempotencyKey)
                .requestHash(requestHash)
                .status(IdempotencyStatus.PROCESSING)
                .build();

        return idempotencyRecordJpaRepository
                .saveAndFlush(record)
                .getId();
    }

    @Override
    @Transactional(
            readOnly = true,
            propagation = Propagation.REQUIRES_NEW
    )
    public IdempotencyRecord findRecord(
            User user,
            String idempotencyKey) {

        return idempotencyRecordJpaRepository
                .findByUserIdAndIdempotencyKey(
                        user.getId(),
                        idempotencyKey
                )
                .orElse(null);
    }

    @Override
    @Transactional
    public void associateOrder(Long recordId, Order order) {

        IdempotencyRecord record = idempotencyRecordJpaRepository
                .findById(recordId)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency record not found"
                ));

        record.setOrder(order);
    }

    @Override
    @Transactional
    public void markCompleted(Long recordId, Order order) {

        IdempotencyRecord record = idempotencyRecordJpaRepository
                .findById(recordId)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency record not found"
                ));

        record.setOrder(order);
        record.setStatus(IdempotencyStatus.COMPLETED);
    }

    @Override
    @Transactional
    public void markFailed(Long recordId) {

        IdempotencyRecord record = idempotencyRecordJpaRepository
                .findById(recordId)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotency record not found"
                ));

        if (record.getStatus() == IdempotencyStatus.PROCESSING) {
            record.setStatus(IdempotencyStatus.FAILED);
        }
    }
}