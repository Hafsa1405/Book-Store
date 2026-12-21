package com.example.bookstore.mapper;

import com.example.bookstore.dto.order.OrderItemResponse;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderMapperTest {
    private final OrderMapper mapper = Mappers.getMapper(OrderMapper.class);

    @Test
    void mapsOrderAndUsesStoredItemSnapshot() {
        Book book = Book.builder().id(10L).title("Current title").price(new BigDecimal("99.00")).build();
        OrderItem item = OrderItem.builder().id(5L).book(book).bookTitle("Original title")
                .price(new BigDecimal("12.50")).quantity(2).build();
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 12, 0);
        Order order = Order.builder().id(42L).totalAmount(new BigDecimal("25.00"))
                .status(OrderStatus.PLACED).paymentMethod(PaymentMethod.UPI)
                .createdAt(createdAt).items(List.of(item)).build();

        OrderResponse response = mapper.toOrderResponse(order);

        assertEquals(42L, response.orderId());
        assertEquals(new BigDecimal("25.00"), response.totalAmount());
        assertEquals(OrderStatus.PLACED, response.status());
        assertEquals(PaymentMethod.UPI, response.paymentMethod());
        assertEquals(createdAt, response.createdAt());
        assertEquals(1, response.items().size());
        OrderItemResponse mappedItem = response.items().get(0);
        assertEquals(5L, mappedItem.id());
        assertEquals(10L, mappedItem.bookId());
        assertEquals("Original title", mappedItem.bookTitle());
        assertEquals(new BigDecimal("12.50"), mappedItem.price());
        assertEquals(2, mappedItem.quantity());
        assertEquals(new BigDecimal("25.00"), mappedItem.subtotal());
    }

    @Test
    void mapsEmptyItemsAndNullInputs() {
        assertTrue(mapper.toOrderResponse(Order.builder().build()).items().isEmpty());
        assertNull(mapper.toOrderResponse(null));
        assertNull(mapper.toOrderItemResponse(null));
    }

    @Test
    void mapsMultipleItemsAndPreservesOrder() {
        OrderItem first = OrderItem.builder().id(1L).bookTitle("First")
                .price(new BigDecimal("2.50")).quantity(2).build();
        OrderItem second = OrderItem.builder().id(2L).bookTitle("Second")
                .price(new BigDecimal("3.00")).quantity(3).build();
        Order order = Order.builder().status(OrderStatus.CANCELLED)
                .items(Arrays.asList(first, null, second)).build();

        OrderResponse response = mapper.toOrderResponse(order);
        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(3, response.items().size());
        assertEquals(mapper.toOrderItemResponse(first), response.items().get(0));
        assertNull(response.items().get(1));
        assertEquals(mapper.toOrderItemResponse(second), response.items().get(2));
        assertNull(response.items().get(0).bookId());
        assertEquals(new BigDecimal("5.00"), response.items().get(0).subtotal());
        assertEquals(new BigDecimal("9.00"), response.items().get(2).subtotal());
    }

    @Test
    void nullItemsCollectionIsPreserved() {
        Order order = Order.builder().items(null).build();
        assertNull(mapper.toOrderResponse(order).items());
    }

    @Test
    void subtotalUsesStoredPriceAndQuantity() {
        OrderItem item = OrderItem.builder().price(new BigDecimal("3.25")).quantity(4).build();
        assertEquals(new BigDecimal("13.00"), mapper.calculateSubtotal(item));
        assertEquals(new BigDecimal("13.00"), mapper.toOrderItemResponse(item).subtotal());
    }

    @Test
    void subtotalRejectsMissingItemPriceOrQuantity() {
        assertThrows(NullPointerException.class, () -> mapper.calculateSubtotal(null));
        OrderItem missingPrice = OrderItem.builder().quantity(1).build();
        OrderItem missingQuantity = OrderItem.builder().price(BigDecimal.ONE).build();
        assertThrows(NullPointerException.class, () -> mapper.calculateSubtotal(missingPrice));
        assertThrows(NullPointerException.class, () -> mapper.calculateSubtotal(missingQuantity));
        assertThrows(NullPointerException.class, () -> mapper.toOrderItemResponse(missingPrice));
        assertThrows(NullPointerException.class, () -> mapper.toOrderItemResponse(missingQuantity));
        assertThrows(NullPointerException.class,
                () -> mapper.toOrderResponse(Order.builder().items(List.of(missingPrice)).build()));
    }
}