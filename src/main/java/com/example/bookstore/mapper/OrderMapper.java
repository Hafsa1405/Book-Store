package com.example.bookstore.mapper;

import com.example.bookstore.dto.order.OrderItemResponse;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;

@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(source = "id", target = "orderId")
    @Mapping(source = "items", target = "items")
    OrderResponse toOrderResponse(Order order);

    @Mapping(source = "id", target = "id")
    @Mapping(source = "book.id", target = "bookId")
    @Mapping(source = "bookTitle", target = "bookTitle")
    @Mapping(source = "price", target = "price")
    @Mapping(source = "quantity", target = "quantity")
    @Mapping(
            target = "subtotal",
            expression = "java(calculateSubtotal(orderItem))"
    )
    OrderItemResponse toOrderItemResponse(OrderItem orderItem);

    default BigDecimal calculateSubtotal(OrderItem orderItem) {
        return orderItem.getPrice()
                .multiply(BigDecimal.valueOf(orderItem.getQuantity()));
    }
}