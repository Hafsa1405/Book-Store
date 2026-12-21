package com.example.bookstore.factory;

import com.example.bookstore.entity.*;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class OrderFactory {

    public Order createOrder(
            User user,
            PaymentMethod paymentMethod,
            BigDecimal totalAmount,
            Cart cart) {

        Order order = Order.builder()
                .user(user)
                .status(OrderStatus.PLACED)
                .paymentMethod(paymentMethod)
                .totalAmount(totalAmount)
                .build();

        for (CartItem cartItem : cart.getItems()) {
            Book book = cartItem.getBook();

            OrderItem orderItem = OrderItem.builder()
                    .book(book)
                    .bookTitle(book.getTitle())
                    .price(book.getPrice())
                    .quantity(cartItem.getQuantity())
                    .build();

            order.addItem(orderItem);
        }

        return order;
    }
}