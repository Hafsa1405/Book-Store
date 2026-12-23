package com.example.bookstore.factory;

import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class OrderFactory {

    public Order createOrder(
            User user,
            PaymentMethod paymentMethod,
            BigDecimal totalAmount,
            Map<Long, Integer> checkoutSnapshot,
            Map<Long, Book> lockedBooks) {

        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PENDING_PAYMENT)
                .paymentMethod(paymentMethod)
                .totalAmount(totalAmount)
                .build();

        for (Map.Entry<Long, Integer> entry : checkoutSnapshot.entrySet()) {

            Book book = lockedBooks.get(entry.getKey());
            Integer quantity = entry.getValue();

            OrderItem orderItem = OrderItem.builder()
                    .book(book)
                    .bookTitle(book.getTitle())
                    .price(book.getPrice())
                    .quantity(quantity)
                    .build();

            order.addItem(orderItem);
        }

        return order;
    }
}