
package com.example.bookstore.repo;

import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class OrderJpaRepositoryTest {

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    private User user;
    private Order order;

    @BeforeEach
    void setUp() {

        user = userJpaRepository.save(User.builder()
                .name("Test User")
                .email("test@example.com")
                .password("password")
                .createdAt(LocalDateTime.now())
                .build());

        order = Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("1000.00"))
                .paymentMethod(PaymentMethod.CARD)
                .createdAt(LocalDateTime.now())
                .build();
    }

    // ---------------------------------------------------------
    // ORIGINAL SAVE TEST
    // ---------------------------------------------------------

    @Test
    void shouldSaveOrder() {

        Order savedOrder = orderJpaRepository.save(order);

        assertThat(savedOrder.getId()).isNotNull();
        assertThat(savedOrder.getUser().getId()).isEqualTo(user.getId());
        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(savedOrder.getTotalAmount())
                .isEqualByComparingTo("1000.00");
    }

    // ---------------------------------------------------------
    // ORIGINAL FIND BY USER ID TESTS
    // ---------------------------------------------------------

    @Test
    void shouldFindOrdersByUserId() {

        orderJpaRepository.save(order);

        Order secondOrder = Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("1500.00"))
                .paymentMethod(PaymentMethod.UPI)
                .createdAt(LocalDateTime.now())
                .build();

        orderJpaRepository.save(secondOrder);

        List<Order> orders = orderJpaRepository.findByUserId(user.getId());

        assertThat(orders).hasSize(2);

        assertThat(orders)
                .allMatch(savedOrder ->
                        savedOrder.getUser().getId().equals(user.getId()));
    }

    @Test
    void shouldReturnEmptyListWhenUserHasNoOrders() {

        List<Order> orders = orderJpaRepository.findByUserId(user.getId());

        assertThat(orders).isEmpty();
    }

    // ---------------------------------------------------------
    // ADDITIONAL USER ISOLATION TEST
    // ---------------------------------------------------------

    @Test
    void shouldNotReturnOrdersBelongingToAnotherUser() {

        orderJpaRepository.save(order);

        User anotherUser = userJpaRepository.save(User.builder()
                .name("Another User")
                .email("another@example.com")
                .password("password")
                .createdAt(LocalDateTime.now())
                .build());

        Order anotherOrder = Order.builder()
                .user(anotherUser)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("2000.00"))
                .paymentMethod(PaymentMethod.UPI)
                .createdAt(LocalDateTime.now())
                .build();

        orderJpaRepository.save(anotherOrder);

        List<Order> orders = orderJpaRepository.findByUserId(user.getId());

        assertThat(orders).hasSize(1);
        assertThat(orders.get(0).getUser().getId()).isEqualTo(user.getId());
    }

    // ---------------------------------------------------------
    // PAGINATION TESTS
    // ---------------------------------------------------------

    @Test
    void shouldReturnPaginatedOrdersByUserId() {

        orderJpaRepository.save(order);

        orderJpaRepository.save(Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("1500.00"))
                .paymentMethod(PaymentMethod.UPI)
                .createdAt(LocalDateTime.now())
                .build());

        Pageable pageable = PageRequest.of(0, 10);

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(1);
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(10);
        assertThat(result.isFirst()).isTrue();
        assertThat(result.isLast()).isTrue();
    }

    @Test
    void shouldReturnFirstPageOfOrders() {

        saveOrders(3);

        Pageable pageable = PageRequest.of(0, 2);

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.isFirst()).isTrue();
        assertThat(result.isLast()).isFalse();
    }

    @Test
    void shouldReturnSecondPageOfOrders() {

        saveOrders(3);

        Pageable pageable = PageRequest.of(1, 2);

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.isFirst()).isFalse();
        assertThat(result.isLast()).isTrue();
    }

    @Test
    void shouldReturnEmptyPageWhenUserHasNoOrders() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void shouldReturnEmptyPageWhenPageIsOutOfRange() {

        saveOrders(3);

        Pageable pageable = PageRequest.of(5, 2);

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(5);
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void shouldReturnPaginatedOrdersOnlyForRequestedUser() {

        saveOrders(2);

        User anotherUser = userJpaRepository.save(User.builder()
                .name("Another User")
                .email("another@example.com")
                .password("password")
                .createdAt(LocalDateTime.now())
                .build());

        orderJpaRepository.save(Order.builder()
                .user(anotherUser)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("2000.00"))
                .paymentMethod(PaymentMethod.UPI)
                .build());

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(2);

        assertThat(result.getContent())
                .allMatch(savedOrder ->
                        savedOrder.getUser().getId().equals(user.getId()));
    }

    // ---------------------------------------------------------
    // SORTING TESTS
    // ---------------------------------------------------------

    @Test
    void shouldReturnOrdersSortedByCreatedAtAscending() {

        LocalDateTime oldest = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime middle = LocalDateTime.of(2026, 1, 2, 10, 0);
        LocalDateTime newest = LocalDateTime.of(2026, 1, 3, 10, 0);

        saveOrderWithDate(oldest);
        saveOrderWithDate(newest);
        saveOrderWithDate(middle);

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.ASC, "createdAt")
        );

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).hasSize(3);

        assertThat(result.getContent())
                .extracting(Order::getCreatedAt)
                .containsExactly(oldest, middle, newest);
    }

    @Test
    void shouldReturnOrdersSortedByCreatedAtDescending() {

        LocalDateTime oldest = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime middle = LocalDateTime.of(2026, 1, 2, 10, 0);
        LocalDateTime newest = LocalDateTime.of(2026, 1, 3, 10, 0);

        saveOrderWithDate(oldest);
        saveOrderWithDate(middle);
        saveOrderWithDate(newest);

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> result = orderJpaRepository.findByUserId(
                user.getId(),
                pageable
        );

        assertThat(result.getContent()).hasSize(3);

        assertThat(result.getContent())
                .extracting(Order::getCreatedAt)
                .containsExactly(newest, middle, oldest);
    }

    // ---------------------------------------------------------
    // ORIGINAL FIND BY ID AND USER ID TESTS
    // ---------------------------------------------------------

    @Test
    void shouldFindOrderByIdAndUserId() {

        Order savedOrder = orderJpaRepository.save(order);

        Optional<Order> result = orderJpaRepository.findByIdAndUserId(
                savedOrder.getId(),
                user.getId()
        );

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedOrder.getId());
        assertThat(result.get().getUser().getId()).isEqualTo(user.getId());
    }

    @Test
    void shouldReturnEmptyWhenOrderDoesNotBelongToUser() {

        Order savedOrder = orderJpaRepository.save(order);

        Optional<Order> result = orderJpaRepository.findByIdAndUserId(
                savedOrder.getId(),
                999L
        );

        assertThat(result).isEmpty();
    }

    // ---------------------------------------------------------
    // HELPER METHODS
    // ---------------------------------------------------------

    private void saveOrders(int count) {

        for (int i = 0; i < count; i++) {

            Order newOrder = Order.builder()
                    .user(user)
                    .status(OrderStatus.PLACED)
                    .totalAmount(new BigDecimal("1000.00"))
                    .paymentMethod(PaymentMethod.CARD)
                    .build();

            orderJpaRepository.save(newOrder);
        }
    }

    private void saveOrderWithDate(LocalDateTime createdAt) {

        Order newOrder = Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("1000.00"))
                .paymentMethod(PaymentMethod.CARD)
                .build();

        // Insert first. @PrePersist assigns the initial timestamp.
        Order savedOrder = orderJpaRepository.saveAndFlush(newOrder);

        // Update the timestamp after insertion.
        savedOrder.setCreatedAt(createdAt);

        orderJpaRepository.saveAndFlush(savedOrder);
    }
}