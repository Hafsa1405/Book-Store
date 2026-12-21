package com.example.bookstore.mapper;

import com.example.bookstore.dto.cart.CartItemResponse;
import com.example.bookstore.dto.cart.CartResponse;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;
import java.util.List;

@Mapper(componentModel = "spring")
public interface CartMapper {

    @Mapping(source = "book.id", target = "bookId")
    @Mapping(source = "book.title", target = "bookTitle")
    @Mapping(source = "book.author", target = "author")
    @Mapping(source = "book.price", target = "price")
    @Mapping(
            target = "subtotal",
            expression = "java(calculateSubtotal(cartItem))"
    )
    CartItemResponse toCartItemResponse(CartItem cartItem);


    @Mapping(source = "id", target = "cartId")
    @Mapping(source = "items", target = "items")
    @Mapping(
            target = "totalItems",
            expression = "java(calculateTotalItems(cart.getItems()))"
    )
    @Mapping(
            target = "totalAmount",
            expression = "java(calculateTotalAmount(cart.getItems()))"
    )
    CartResponse toCartResponse(Cart cart);


    List<CartItemResponse> toCartItemResponseList(
            List<CartItem> cartItems
    );

    default BigDecimal calculateSubtotal(CartItem cartItem) {
        return cartItem.getBook().getPrice()
                .multiply(BigDecimal.valueOf(cartItem.getQuantity()));
    }


    default Integer calculateTotalItems(List<CartItem> items) {
        return items.stream()
                .mapToInt(CartItem::getQuantity)
                .sum();
    }

    default BigDecimal calculateTotalAmount(List<CartItem> items) {
        return items.stream()
                .map(this::calculateSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}