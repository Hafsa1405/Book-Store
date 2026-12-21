package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class OrderItemJpaRepositoryTest {

    @Autowired
    private OrderItemJpaRepository orderItemJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @Autowired
    private EntityManager entityManager;

    private Order order;
    private Book book;

    @BeforeEach
    void setUp() {

        User user = userJpaRepository.save(
                User.builder()
                        .name("Test User")
                        .email("test@example.com")
                        .password("password")
                        .createdAt(LocalDateTime.now())
                        .build()
        );

        book = bookJpaRepository.save(
                Book.builder()
                        .title("Clean Code")
                        .author("Robert C. Martin")
                        .genre(BookGenre.values()[0])
                        .price(new BigDecimal("500.00"))
                        .availableQuantity(10)
                        .build()
        );

        order = orderJpaRepository.save(
                Order.builder()
                        .user(user)
                        .status(OrderStatus.PLACED)
                        .totalAmount(new BigDecimal("1000.00"))
                        .paymentMethod(PaymentMethod.CARD)
                        .createdAt(LocalDateTime.now())
                        .build()
        );
    }

    @Test
    void shouldSaveOrderItem() {

        OrderItem orderItem = OrderItem.builder()
                .order(order)
                .book(book)
                .bookTitle(book.getTitle())
                .price(book.getPrice())
                .quantity(2)
                .build();

        OrderItem savedItem = orderItemJpaRepository.save(orderItem);

        assertThat(savedItem.getId()).isNotNull();
        assertThat(savedItem.getBookTitle()).isEqualTo("Clean Code");
        assertThat(savedItem.getQuantity()).isEqualTo(2);
    }

    @Test
    void shouldSaveAllOrderItems() {

        OrderItem firstItem = OrderItem.builder()
                .order(order)
                .book(book)
                .bookTitle(book.getTitle())
                .price(book.getPrice())
                .quantity(2)
                .build();

        OrderItem secondItem = OrderItem.builder()
                .order(order)
                .book(book)
                .bookTitle(book.getTitle())
                .price(new BigDecimal("600.00"))
                .quantity(1)
                .build();

        List<OrderItem> savedItems = orderItemJpaRepository.saveAll(
                List.of(firstItem, secondItem)
        );

        assertThat(savedItems).hasSize(2);
        assertThat(savedItems)
                .allMatch(item -> item.getId() != null);
    }

    @Test
    void shouldDeleteOrderItem() {

        OrderItem orderItem = orderItemJpaRepository.save(
                OrderItem.builder()
                        .order(order)
                        .book(book)
                        .bookTitle(book.getTitle())
                        .price(book.getPrice())
                        .quantity(2)
                        .build()
        );

        Long orderItemId = orderItem.getId();

        orderItemJpaRepository.delete(orderItem);

        entityManager.flush();
        entityManager.clear();

        assertThat(orderItemJpaRepository.findById(orderItemId))
                .isEmpty();
    }
}