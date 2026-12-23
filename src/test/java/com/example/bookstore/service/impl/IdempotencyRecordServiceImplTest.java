package com.example.bookstore.service.impl;

import com.example.bookstore.entity.IdempotencyRecord;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.IdempotencyStatus;
import com.example.bookstore.repo.IdempotencyRecordJpaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyRecordServiceImplTest {

    private static final Long RECORD_ID = 1L;
    private static final Long USER_ID = 10L;
    private static final String IDEMPOTENCY_KEY = "checkout-key-123";
    private static final String REQUEST_HASH = "abc123hash";

    @Mock
    private IdempotencyRecordJpaRepository idempotencyRecordJpaRepository;

    @InjectMocks
    private IdempotencyRecordServiceImpl service;

    @Test
    void reserveKey_shouldSaveProcessingRecordAndReturnId() {

        User user = mock(User.class);

        when(idempotencyRecordJpaRepository.saveAndFlush(
                any(IdempotencyRecord.class)
        )).thenAnswer(invocation -> {
            IdempotencyRecord record = invocation.getArgument(0);
            record.setId(RECORD_ID);
            return record;
        });

        Long result = service.reserveKey(
                user,
                IDEMPOTENCY_KEY,
                REQUEST_HASH
        );

        assertEquals(RECORD_ID, result);

        verify(idempotencyRecordJpaRepository)
                .saveAndFlush(argThat(record ->
                        record.getUser() == user
                                && record.getIdempotencyKey()
                                .equals(IDEMPOTENCY_KEY)
                                && record.getRequestHash()
                                .equals(REQUEST_HASH)
                                && record.getStatus()
                                == IdempotencyStatus.PROCESSING
                ));
    }

    @Test
    void findRecord_shouldReturnRecordWhenItExists() {

        User user = mock(User.class);
        when(user.getId()).thenReturn(USER_ID);

        IdempotencyRecord record = mock(IdempotencyRecord.class);

        when(idempotencyRecordJpaRepository
                .findByUserIdAndIdempotencyKey(
                        USER_ID,
                        IDEMPOTENCY_KEY
                )).thenReturn(Optional.of(record));

        IdempotencyRecord result = service.findRecord(
                user,
                IDEMPOTENCY_KEY
        );

        assertSame(record, result);

        verify(idempotencyRecordJpaRepository)
                .findByUserIdAndIdempotencyKey(
                        USER_ID,
                        IDEMPOTENCY_KEY
                );
    }

    @Test
    void findRecord_shouldReturnNullWhenRecordDoesNotExist() {

        User user = mock(User.class);
        when(user.getId()).thenReturn(USER_ID);

        when(idempotencyRecordJpaRepository
                .findByUserIdAndIdempotencyKey(
                        USER_ID,
                        IDEMPOTENCY_KEY
                )).thenReturn(Optional.empty());

        IdempotencyRecord result = service.findRecord(
                user,
                IDEMPOTENCY_KEY
        );

        assertNull(result);
    }

    @Test
    void associateOrder_shouldAssociateOrderWithRecord() {

        IdempotencyRecord record = mock(IdempotencyRecord.class);
        Order order = mock(Order.class);

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.of(record));

        service.associateOrder(RECORD_ID, order);

        verify(idempotencyRecordJpaRepository).findById(RECORD_ID);

        verify(record).setOrder(order);

        // Associating an order should not complete the record.
        verify(record, never()).setStatus(any(IdempotencyStatus.class));
    }

    @Test
    void associateOrder_shouldThrowExceptionWhenRecordDoesNotExist() {

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> service.associateOrder(
                        RECORD_ID,
                        mock(Order.class)
                )
        );

        verify(idempotencyRecordJpaRepository).findById(RECORD_ID);
    }

    @Test
    void markCompleted_shouldSetOrderAndCompletedStatus() {

        IdempotencyRecord record = mock(IdempotencyRecord.class);
        Order order = mock(Order.class);

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.of(record));

        service.markCompleted(RECORD_ID, order);

        verify(record).setOrder(order);
        verify(record).setStatus(IdempotencyStatus.COMPLETED);
    }

    @Test
    void markCompleted_shouldThrowExceptionWhenRecordDoesNotExist() {

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> service.markCompleted(
                        RECORD_ID,
                        mock(Order.class)
                )
        );
    }

    @Test
    void markFailed_shouldSetFailedStatusWhenRecordIsProcessing() {

        IdempotencyRecord record = mock(IdempotencyRecord.class);

        when(record.getStatus())
                .thenReturn(IdempotencyStatus.PROCESSING);

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.of(record));

        service.markFailed(RECORD_ID);

        verify(record).setStatus(IdempotencyStatus.FAILED);
    }

    @Test
    void markFailed_shouldNotChangeStatusWhenRecordIsAlreadyCompleted() {

        IdempotencyRecord record = mock(IdempotencyRecord.class);

        when(record.getStatus())
                .thenReturn(IdempotencyStatus.COMPLETED);

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.of(record));

        service.markFailed(RECORD_ID);

        verify(record, never())
                .setStatus(any(IdempotencyStatus.class));
    }

    @Test
    void markFailed_shouldNotChangeStatusWhenRecordIsAlreadyFailed() {

        IdempotencyRecord record = mock(IdempotencyRecord.class);

        when(record.getStatus())
                .thenReturn(IdempotencyStatus.FAILED);

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.of(record));

        service.markFailed(RECORD_ID);

        verify(record, never())
                .setStatus(any(IdempotencyStatus.class));
    }

    @Test
    void markFailed_shouldThrowExceptionWhenRecordDoesNotExist() {

        when(idempotencyRecordJpaRepository.findById(RECORD_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> service.markFailed(RECORD_ID)
        );
    }
}
