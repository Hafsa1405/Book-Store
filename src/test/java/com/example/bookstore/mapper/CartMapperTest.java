package com.example.bookstore.mapper;

import com.example.bookstore.dto.cart.CartItemResponse;
import com.example.bookstore.dto.cart.CartResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CartMapperTest {
    private final CartMapper mapper = Mappers.getMapper(CartMapper.class);

    @Test
    void mapsItemAndCalculatesSubtotalFromBookPrice() {
        CartItem item = item(11L, 7L, "Book", "Author", "12.50", 3);
        assertEquals(new CartItemResponse(11L, 7L, "Book", "Author", new BigDecimal("12.50"), 3,
                new BigDecimal("37.50")), mapper.toCartItemResponse(item));
        assertEquals(new BigDecimal("37.50"), mapper.calculateSubtotal(item));
    }

    @Test
    void mapsCartWithMultipleItemsAndComputesTotals() {
        CartItem first = item(11L, 7L, "First", "A", "12.50", 2);
        CartItem second = item(12L, 8L, "Second", "B", "3.25", 3);
        Cart cart = Cart.builder().id(5L).items(List.of(first, second)).build();

        CartResponse response = mapper.toCartResponse(cart);
        assertEquals(5L, response.cartId());
        assertEquals(5, response.totalItems());
        assertEquals(new BigDecimal("34.75"), response.totalAmount());
        assertEquals(List.of(mapper.toCartItemResponse(first), mapper.toCartItemResponse(second)), response.items());
        assertEquals(5, mapper.calculateTotalItems(cart.getItems()));
        assertEquals(new BigDecimal("34.75"), mapper.calculateTotalAmount(cart.getItems()));
    }

    @Test
    void handlesEmptyCartAndNullMappingInputs() {
        CartResponse response = mapper.toCartResponse(Cart.builder().id(5L).build());
        assertEquals(5L, response.cartId());
        assertTrue(response.items().isEmpty());
        assertEquals(0, response.totalItems());
        assertEquals(BigDecimal.ZERO, response.totalAmount());
        assertNull(mapper.toCartResponse(null));
        assertNull(mapper.toCartItemResponse(null));
        assertNull(mapper.toCartItemResponseList(null));
        assertTrue(mapper.toCartItemResponseList(List.of()).isEmpty());
        assertEquals(0, mapper.calculateTotalItems(List.of()));
        assertEquals(BigDecimal.ZERO, mapper.calculateTotalAmount(List.of()));
    }

    @Test
    void itemListPreservesOrderingAndNullEntries() {
        CartItem item = item(11L, 7L, "Book", "Author", "2.50", 2);
        List<CartItemResponse> mapped = mapper.toCartItemResponseList(Arrays.asList(null, item));
        assertEquals(2, mapped.size());
        assertNull(mapped.get(0));
        assertEquals(mapper.toCartItemResponse(item), mapped.get(1));
    }

    @Test
    void itemMappingRejectsMissingFieldsRequiredForSubtotal() {
        assertThrows(NullPointerException.class, () -> mapper.toCartItemResponse(CartItem.builder().quantity(1).build()));
        assertThrows(NullPointerException.class, () -> mapper.toCartItemResponse(
                CartItem.builder().book(Book.builder().build()).quantity(1).build()));
        assertThrows(NullPointerException.class, () -> mapper.toCartItemResponse(
                CartItem.builder().book(Book.builder().price(BigDecimal.ONE).build()).build()));
    }

    @Test
    void cartTotalsRejectNullCollectionsOrInvalidItems() {
        assertThrows(NullPointerException.class, () -> mapper.toCartResponse(Cart.builder().items(null).build()));
        assertThrows(NullPointerException.class, () -> mapper.calculateTotalItems(null));
        assertThrows(NullPointerException.class, () -> mapper.calculateTotalAmount(null));
        assertThrows(NullPointerException.class, () -> mapper.calculateTotalItems(Arrays.asList((CartItem) null)));
        assertThrows(NullPointerException.class, () -> mapper.calculateTotalAmount(Arrays.asList((CartItem) null)));
        assertThrows(NullPointerException.class, () -> mapper.calculateTotalItems(
                List.of(CartItem.builder().build())));
    }

    private CartItem item(Long id, Long bookId, String title, String author, String price, int quantity) {
        Book book = Book.builder().id(bookId).title(title).author(author).price(new BigDecimal(price)).build();
        return CartItem.builder().id(id).book(book).quantity(quantity).build();
    }
}