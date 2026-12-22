
package com.example.bookstore.repo;

import com.example.bookstore.entity.IdempotencyRecord;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.IdempotencyStatus;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class IdempotencyRecordJpaRepositoryTest {

    private static final String IDEMPOTENCY_KEY = "checkout-key-123";
    private static final String REQUEST_HASH = "abc123hash";

    @Autowired
    private IdempotencyRecordJpaRepository idempotencyRecordJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Test
    void save_shouldPersistIdempotencyRecord() {

        User user = saveUser("test@example.com");

        IdempotencyRecord record = createRecord(
                user,
                IDEMPOTENCY_KEY
        );

        IdempotencyRecord savedRecord =
                idempotencyRecordJpaRepository.saveAndFlush(record);

        assertNotNull(savedRecord.getId());
        assertEquals(user.getId(), savedRecord.getUser().getId());
        assertEquals(IDEMPOTENCY_KEY, savedRecord.getIdempotencyKey());
        assertEquals(REQUEST_HASH, savedRecord.getRequestHash());
        assertEquals(
                IdempotencyStatus.PROCESSING,
                savedRecord.getStatus()
        );
        assertNotNull(savedRecord.getCreatedAt());
    }

    @Test
    void findByUserIdAndIdempotencyKey_shouldReturnRecordWhenItExists() {

        User user = saveUser("test@example.com");

        IdempotencyRecord record = createRecord(
                user,
                IDEMPOTENCY_KEY
        );

        idempotencyRecordJpaRepository.saveAndFlush(record);

        Optional<IdempotencyRecord> result =
                idempotencyRecordJpaRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                IDEMPOTENCY_KEY
                        );

        assertTrue(result.isPresent());
        assertEquals(
                IDEMPOTENCY_KEY,
                result.get().getIdempotencyKey()
        );
        assertEquals(
                user.getId(),
                result.get().getUser().getId()
        );
    }

    @Test
    void findByUserIdAndIdempotencyKey_shouldReturnEmptyWhenRecordDoesNotExist() {

        User user = saveUser("test@example.com");

        Optional<IdempotencyRecord> result =
                idempotencyRecordJpaRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                "unknown-key"
                        );

        assertTrue(result.isEmpty());
    }

    @Test
    void findByUserIdAndIdempotencyKey_shouldNotReturnAnotherUsersRecord() {

        User firstUser = saveUser("first@example.com");
        User secondUser = saveUser("second@example.com");

        IdempotencyRecord record = createRecord(
                firstUser,
                IDEMPOTENCY_KEY
        );

        idempotencyRecordJpaRepository.saveAndFlush(record);

        Optional<IdempotencyRecord> result =
                idempotencyRecordJpaRepository
                        .findByUserIdAndIdempotencyKey(
                                secondUser.getId(),
                                IDEMPOTENCY_KEY
                        );

        assertTrue(result.isEmpty());
    }

    @Test
    void save_shouldRejectDuplicateKeyForSameUser() {

        User user = saveUser("test@example.com");

        IdempotencyRecord firstRecord = createRecord(
                user,
                IDEMPOTENCY_KEY
        );

        idempotencyRecordJpaRepository.saveAndFlush(firstRecord);

        IdempotencyRecord duplicateRecord = createRecord(
                user,
                IDEMPOTENCY_KEY
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> idempotencyRecordJpaRepository
                        .saveAndFlush(duplicateRecord)
        );
    }

    @Test
    void save_shouldAllowSameKeyForDifferentUsers() {

        User firstUser = saveUser("first@example.com");
        User secondUser = saveUser("second@example.com");

        IdempotencyRecord firstRecord = createRecord(
                firstUser,
                IDEMPOTENCY_KEY
        );

        IdempotencyRecord secondRecord = createRecord(
                secondUser,
                IDEMPOTENCY_KEY
        );

        IdempotencyRecord savedFirst =
                idempotencyRecordJpaRepository.saveAndFlush(firstRecord);

        IdempotencyRecord savedSecond =
                idempotencyRecordJpaRepository.saveAndFlush(secondRecord);

        assertNotNull(savedFirst.getId());
        assertNotNull(savedSecond.getId());
        assertNotEquals(savedFirst.getId(), savedSecond.getId());
    }

    @Test
    void save_shouldPersistAssociatedOrder() {

        User user = saveUser("test@example.com");

        Order order = Order.builder()
                .user(user)
                .paymentMethod(PaymentMethod.CARD)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("100.00"))
                .build();

        Order savedOrder = orderJpaRepository.saveAndFlush(order);

        IdempotencyRecord record = createRecord(
                user,
                IDEMPOTENCY_KEY
        );

        record.setOrder(savedOrder);

        IdempotencyRecord savedRecord =
                idempotencyRecordJpaRepository.saveAndFlush(record);

        Optional<IdempotencyRecord> result =
                idempotencyRecordJpaRepository
                        .findByUserIdAndIdempotencyKey(
                                user.getId(),
                                IDEMPOTENCY_KEY
                        );

        assertTrue(result.isPresent());
        assertNotNull(result.get().getOrder());
        assertEquals(
                savedOrder.getId(),
                result.get().getOrder().getId()
        );
    }

    private User saveUser(String email) {

        User user = new User();

        user.setName("Test User");
        user.setEmail(email);
        user.setPassword("encoded-password");

        return userJpaRepository.saveAndFlush(user);
    }

    private IdempotencyRecord createRecord(
            User user,
            String idempotencyKey) {

        return IdempotencyRecord.builder()
                .user(user)
                .idempotencyKey(idempotencyKey)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.PROCESSING)
                .build();
    }
}
