package com.example.bookstore.service.impl;

import com.example.bookstore.dto.cart.AddCartItemRequest;
import com.example.bookstore.dto.cart.CartResponse;
import com.example.bookstore.dto.cart.UpdateCartItemRequest;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.exception.BookNotFoundException;
import com.example.bookstore.exception.CartItemNotFoundException;
import com.example.bookstore.exception.CartNotFoundException;
import com.example.bookstore.exception.OutOfStockException;
import com.example.bookstore.mapper.CartMapper;
import com.example.bookstore.repo.BookJpaRepository;
import com.example.bookstore.repo.CartItemJpaRepository;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.service.CurrentUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    private static final String EMAIL = "reader@example.com";

    @Mock
    private CartJpaRepository cartJpaRepository;

    @Mock
    private CartItemJpaRepository cartItemJpaRepository;

    @Mock
    private BookJpaRepository bookJpaRepository;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private CartMapper cartMapper;

    private CartServiceImpl service;

    private User user;
    private Cart cart;
    private Book book;

    @BeforeEach
    void setUp() {
        service = new CartServiceImpl(
                cartJpaRepository,
                cartItemJpaRepository,
                bookJpaRepository,
                currentUserService,
                cartMapper
        );

        user = User.builder()
                .id(1L)
                .email(EMAIL)
                .build();

        cart = Cart.builder()
                .id(2L)
                .user(user)
                .build();

        book = Book.builder()
                .id(3L)
                .title("Clean Code")
                .availableQuantity(5)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        "password"
                )
        );
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ---------------- GET CART ----------------

    @Test
    void getCartReturnsMappedCart() {

        existingCart();

        CartResponse response = response();

        when(cartMapper.toCartResponse(cart))
                .thenReturn(response);

        assertSame(response, service.getCart());

        verify(cartJpaRepository).findByUserId(1L);
        verify(cartJpaRepository, never()).save(any());
        verify(cartMapper).toCartResponse(cart);
    }

    @Test
    void getCartThrowsWhenCartDoesNotExist() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        CartNotFoundException exception = assertThrows(
                CartNotFoundException.class,
                () -> service.getCart()
        );

        assertEquals(
                "Your cart is empty. Please add items to your cart.",
                exception.getMessage()
        );

        verify(cartJpaRepository).findByUserId(1L);
        verify(cartJpaRepository, never()).save(any());

        verifyNoInteractions(
                cartMapper,
                bookJpaRepository,
                cartItemJpaRepository
        );
    }

    // ---------------- ADD CART ITEM ----------------

    @Test
    void addNewItemToExistingCartAtStockLimit() {

        existingCart();

        when(bookJpaRepository.findById(3L))
                .thenReturn(Optional.of(book));

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.empty());

        CartResponse response = response();

        when(cartMapper.toCartResponse(cart))
                .thenReturn(response);

        assertSame(
                response,
                service.addItem(new AddCartItemRequest(3L, 5))
        );

        assertEquals(1, cart.getItems().size());

        CartItem addedItem = cart.getItems().get(0);

        assertSame(cart, addedItem.getCart());
        assertSame(book, addedItem.getBook());
        assertEquals(5, addedItem.getQuantity());

        verify(cartJpaRepository).save(cart);
        verify(cartMapper).toCartResponse(cart);
    }

    @Test
    void addRejectsWhenCartDoesNotExist() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        CartNotFoundException exception = assertThrows(
                CartNotFoundException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 1))
        );

        assertEquals(
                "Your cart is empty. Please add items to your cart.",
                exception.getMessage()
        );

        verify(cartJpaRepository).findByUserId(1L);
        verify(cartJpaRepository, never()).save(any());

        // Book lookup should not happen if the cart does not exist.
        verifyNoInteractions(
                bookJpaRepository,
                cartItemJpaRepository,
                cartMapper
        );
    }

    @Test
    void addExistingItemIncreasesQuantityAtStockLimit() {

        existingCart();

        CartItem existingItem = item(2);

        cart.addItem(existingItem);

        when(bookJpaRepository.findById(3L))
                .thenReturn(Optional.of(book));

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        CartResponse response = response();

        when(cartMapper.toCartResponse(cart))
                .thenReturn(response);

        assertSame(
                response,
                service.addItem(new AddCartItemRequest(3L, 3))
        );

        assertEquals(5, existingItem.getQuantity());
        assertEquals(1, cart.getItems().size());

        verify(cartJpaRepository).save(cart);
    }

    @Test
    void addRejectsMissingBook() {

        existingCart();

        when(bookJpaRepository.findById(3L))
                .thenReturn(Optional.empty());

        BookNotFoundException exception = assertThrows(
                BookNotFoundException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 1))
        );

        assertEquals(
                "Book not found with id: 3",
                exception.getMessage()
        );

        verifyNoInteractions(cartItemJpaRepository, cartMapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void addRejectsNewItemWhenStockInsufficient() {

        existingCart();

        when(bookJpaRepository.findById(3L))
                .thenReturn(Optional.of(book));

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.empty());

        OutOfStockException exception = assertThrows(
                OutOfStockException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 6))
        );

        assertTrue(exception.getMessage().contains("Clean Code"));
        assertTrue(cart.getItems().isEmpty());

        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(cartMapper);
    }

    @Test
    void addRejectsIncrementWhenCombinedQuantityExceedsStock() {

        existingCart();

        CartItem existingItem = item(4);

        cart.addItem(existingItem);

        when(bookJpaRepository.findById(3L))
                .thenReturn(Optional.of(book));

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        assertThrows(
                OutOfStockException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 2))
        );

        assertEquals(4, existingItem.getQuantity());

        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(cartMapper);
    }

    // ---------------- UPDATE CART ITEM ----------------

    @Test
    void updateChangesQuantityAtStockLimit() {

        existingCart();

        CartItem existingItem = item(1);

        cart.addItem(existingItem);

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        CartResponse response = response();

        when(cartMapper.toCartResponse(cart))
                .thenReturn(response);

        assertSame(
                response,
                service.updateItem(
                        3L,
                        new UpdateCartItemRequest(5)
                )
        );

        assertEquals(5, existingItem.getQuantity());

        verify(cartJpaRepository).save(cart);
        verify(cartMapper).toCartResponse(cart);
    }

    @Test
    void updateRejectsInsufficientStockWithoutChangingItem() {

        existingCart();

        CartItem existingItem = item(1);

        cart.addItem(existingItem);

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        assertThrows(
                OutOfStockException.class,
                () -> service.updateItem(
                        3L,
                        new UpdateCartItemRequest(6)
                )
        );

        assertEquals(1, existingItem.getQuantity());

        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(cartMapper);
    }

    @Test
    void updateAndRemoveRejectMissingItems() {

        existingCart();

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.empty());

        CartItemNotFoundException updateException = assertThrows(
                CartItemNotFoundException.class,
                () -> service.updateItem(
                        3L,
                        new UpdateCartItemRequest(1)
                )
        );

        CartItemNotFoundException removeException = assertThrows(
                CartItemNotFoundException.class,
                () -> service.removeItem(3L)
        );

        assertEquals(
                "Book with id 3 not found in your cart.",
                updateException.getMessage()
        );

        assertEquals(
                updateException.getMessage(),
                removeException.getMessage()
        );

        verify(cartItemJpaRepository, never()).delete(any());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(cartMapper);
    }

    @Test
    void updateAndRemoveRejectMissingCart() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                CartNotFoundException.class,
                () -> service.updateItem(
                        3L,
                        new UpdateCartItemRequest(1)
                )
        );

        assertThrows(
                CartNotFoundException.class,
                () -> service.removeItem(3L)
        );

        verifyNoInteractions(
                cartItemJpaRepository,
                cartMapper
        );
    }

    // ---------------- REMOVE CART ITEM ----------------

    @Test
    void removeDeletesItemAndReturnsUpdatedCart() {

        existingCart();

        CartItem existingItem = item(2);

        cart.addItem(existingItem);

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        CartResponse response = response();

        when(cartMapper.toCartResponse(cart))
                .thenReturn(response);

        assertSame(
                response,
                service.removeItem(3L)
        );

        assertTrue(cart.getItems().isEmpty());

        verify(cartItemJpaRepository).delete(existingItem);
        verify(cartMapper).toCartResponse(cart);
    }

    // ---------------- USER VALIDATION ----------------

    @Test
    void missingUserFailsAllOperationsBeforeCartAccess() {

        when(currentUserService.getCurrentUser())
                .thenThrow(
                        new UsernameNotFoundException("User not found")
                );

        assertEquals(
                "User not found",
                assertThrows(
                        UsernameNotFoundException.class,
                        service::getCart
                ).getMessage()
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 1))
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.updateItem(
                        3L,
                        new UpdateCartItemRequest(1)
                )
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.removeItem(3L)
        );

        verifyNoInteractions(
                cartJpaRepository,
                cartItemJpaRepository,
                bookJpaRepository,
                cartMapper
        );
    }

    // ---------------- FAILURE SCENARIOS ----------------

    @Test
    void repositoryFailurePropagatesWithoutMapping() {

        existingCart();

        IllegalStateException failure =
                new IllegalStateException("database failure");

        when(bookJpaRepository.findById(3L))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.addItem(new AddCartItemRequest(3L, 1))
                )
        );

        verifyNoInteractions(cartItemJpaRepository, cartMapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void saveFailurePropagatesWithoutMapping() {

        existingCart();

        CartItem existingItem = item(1);

        cart.addItem(existingItem);

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        IllegalStateException failure =
                new IllegalStateException("save failure");

        when(cartJpaRepository.save(cart))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.updateItem(
                                3L,
                                new UpdateCartItemRequest(2)
                        )
                )
        );

        verifyNoInteractions(cartMapper);
    }

    @Test
    void deleteFailurePropagatesWithoutMapping() {

        existingCart();

        CartItem existingItem = item(1);

        cart.addItem(existingItem);

        when(cartItemJpaRepository.findByCartIdAndBookId(2L, 3L))
                .thenReturn(Optional.of(existingItem));

        IllegalStateException failure =
                new IllegalStateException("delete failure");

        doThrow(failure)
                .when(cartItemJpaRepository)
                .delete(existingItem);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.removeItem(3L)
                )
        );

        verifyNoInteractions(cartMapper);
    }

    @Test
    void mappingFailurePropagates() {

        existingCart();

        IllegalStateException failure =
                new IllegalStateException("mapping failure");

        when(cartMapper.toCartResponse(cart))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        service::getCart
                )
        );
    }

    // ---------------- HELPER METHODS ----------------

    private void loggedIn() {

        when(currentUserService.getCurrentUser())
                .thenReturn(user);
    }

    private void existingCart() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart));
    }

    private CartItem item(int quantity) {

        return CartItem.builder()
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build();
    }

    private CartResponse response() {

        return new CartResponse(
                2L,
                List.of(),
                0,
                BigDecimal.ZERO
        );
    }
}