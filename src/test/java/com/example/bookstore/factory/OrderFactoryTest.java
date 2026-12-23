package com.example.bookstore.factory;

import com.example.bookstore.entity.*;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class OrderFactoryTest {

    private final OrderFactory orderFactory = new OrderFactory();

    @Test
    void createOrderCreatesOrderWithCorrectDetails() {
        User user = User.builder()
                .id(1L)
                .email("reader@example.com")
                .build();

        Map<Long, Integer> checkoutSnapshot = new LinkedHashMap<>();
        Map<Long, Book> lockedBooks = new LinkedHashMap<>();

        BigDecimal totalAmount = new BigDecimal("100.00");

        Order order = orderFactory.createOrder(
                user,
                PaymentMethod.CARD,
                totalAmount,
                checkoutSnapshot,
                lockedBooks
        );

        assertNotNull(order);
        assertSame(user, order.getUser());
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
        assertEquals(PaymentMethod.CARD, order.getPaymentMethod());
        assertEquals(totalAmount, order.getTotalAmount());
        assertTrue(order.getItems().isEmpty());
    }

    @Test
    void createOrderCreatesOrderItemsFromCartItems() {
        Book book = Book.builder()
                .id(1L)
                .title("Clean Code")
                .price(new BigDecimal("50.00"))
                .build();

        Map<Long, Integer> checkoutSnapshot = new LinkedHashMap<>();
        checkoutSnapshot.put(1L, 2);

        Map<Long, Book> lockedBooks = new LinkedHashMap<>();
        lockedBooks.put(1L, book);

        User user = User.builder()
                .id(1L)
                .build();

        Order order = orderFactory.createOrder(
                user,
                PaymentMethod.CARD,
                new BigDecimal("100.00"),
                checkoutSnapshot,
                lockedBooks
        );

        assertEquals(1, order.getItems().size());

        OrderItem orderItem = order.getItems().get(0);

        assertSame(book, orderItem.getBook());
        assertEquals("Clean Code", orderItem.getBookTitle());
        assertEquals(new BigDecimal("50.00"), orderItem.getPrice());
        assertEquals(2, orderItem.getQuantity());
    }

    @Test
    void createOrderSetsOrderReferenceInEachOrderItem() {
        Book book = Book.builder()
                .id(1L)
                .title("Clean Code")
                .price(new BigDecimal("50.00"))
                .build();

        Map<Long, Integer> checkoutSnapshot = new LinkedHashMap<>();
        checkoutSnapshot.put(1L, 1);

        Map<Long, Book> lockedBooks = new LinkedHashMap<>();
        lockedBooks.put(1L, book);

        Order order = orderFactory.createOrder(
                User.builder().id(1L).build(),
                PaymentMethod.UPI,
                new BigDecimal("50.00"),
                checkoutSnapshot,
                lockedBooks
        );

        assertSame(order, order.getItems().get(0).getOrder());
    }
}