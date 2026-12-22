package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.enums.PaymentMethod;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RequestHashServiceImplTest {

    private final RequestHashServiceImpl service =
            new RequestHashServiceImpl();

    @Test
    void generateHash_shouldReturnConsistentHashForSameRequest() {

        CheckoutRequest request =
                new CheckoutRequest(PaymentMethod.CARD);

        Cart cart = createCart(
                new long[][]{
                        {1, 2},
                        {2, 3}
                }
        );

        String firstHash = service.generateHash(request, cart);
        String secondHash = service.generateHash(request, cart);

        assertEquals(firstHash, secondHash);
    }

    @Test
    void generateHash_shouldReturnSameHashRegardlessOfCartItemOrder() {

        CheckoutRequest request =
                new CheckoutRequest(PaymentMethod.CARD);

        Cart firstCart = createCart(
                new long[][]{
                        {1, 2},
                        {2, 3}
                }
        );

        Cart secondCart = createCart(
                new long[][]{
                        {2, 3},
                        {1, 2}
                }
        );

        String firstHash = service.generateHash(request, firstCart);
        String secondHash = service.generateHash(request, secondCart);

        assertEquals(firstHash, secondHash);
    }

    @Test
    void generateHash_shouldReturnDifferentHashForDifferentPaymentMethod() {

        Cart cart = createCart(
                new long[][]{
                        {1, 2}
                }
        );

        String cardHash = service.generateHash(
                new CheckoutRequest(PaymentMethod.CARD),
                cart
        );

        String upiHash = service.generateHash(
                new CheckoutRequest(PaymentMethod.UPI),
                cart
        );

        assertNotEquals(cardHash, upiHash);
    }

    @Test
    void generateHash_shouldReturnDifferentHashWhenCartQuantityChanges() {

        CheckoutRequest request =
                new CheckoutRequest(PaymentMethod.CARD);

        Cart firstCart = createCart(
                new long[][]{
                        {1, 2}
                }
        );

        Cart secondCart = createCart(
                new long[][]{
                        {1, 3}
                }
        );

        String firstHash = service.generateHash(request, firstCart);
        String secondHash = service.generateHash(request, secondCart);

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void generateHash_shouldReturnDifferentHashWhenBookChanges() {

        CheckoutRequest request =
                new CheckoutRequest(PaymentMethod.CARD);

        Cart firstCart = createCart(
                new long[][]{
                        {1, 2}
                }
        );

        Cart secondCart = createCart(
                new long[][]{
                        {2, 2}
                }
        );

        String firstHash = service.generateHash(request, firstCart);
        String secondHash = service.generateHash(request, secondCart);

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void generateHash_shouldReturnSha256Hash() {

        CheckoutRequest request =
                new CheckoutRequest(PaymentMethod.CARD);

        Cart cart = createCart(
                new long[][]{
                        {1, 2}
                }
        );

        String hash = service.generateHash(request, cart);

        assertNotNull(hash);
        assertEquals(64, hash.length());
        assertTrue(hash.matches("[a-f0-9]{64}"));
    }

    private Cart createCart(long[][] items) {

        Cart cart = mock(Cart.class);

        List<CartItem> cartItems = java.util.Arrays.stream(items)
                .map(item -> {
                    Book book = mock(Book.class);
                    when(book.getId()).thenReturn(item[0]);

                    CartItem cartItem = mock(CartItem.class);
                    when(cartItem.getBook()).thenReturn(book);
                    when(cartItem.getQuantity()).thenReturn((int) item[1]);

                    return cartItem;
                })
                .toList();

        when(cart.getItems()).thenReturn(cartItems);

        return cart;
    }
}
