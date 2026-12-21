package com.example.bookstore.repo;

import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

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

    @Test
    void shouldSaveOrder() {

        Order savedOrder = orderJpaRepository.save(order);

        assertThat(savedOrder.getId()).isNotNull();
        assertThat(savedOrder.getUser().getId()).isEqualTo(user.getId());
        assertThat(savedOrder.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(savedOrder.getTotalAmount())
                .isEqualByComparingTo("1000.00");
    }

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
}