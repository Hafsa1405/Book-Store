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
import org.mockito.ArgumentCaptor;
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
    @Mock private CartJpaRepository cartJpaRepository;
    @Mock private CartItemJpaRepository itemJpaRepository;
    @Mock private BookJpaRepository bookJpaRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private CartMapper mapper;
    private CartServiceImpl service;
    private User user;
    private Cart cart;
    private Book book;

    @BeforeEach
    void setUp() {
        service = new CartServiceImpl(cartJpaRepository, itemJpaRepository, bookJpaRepository, currentUserService, mapper);
        user = User.builder().id(1L).email(EMAIL).build();
        cart = Cart.builder().id(2L).user(user).build();
        book = Book.builder().id(3L).title("Book").availableQuantity(5).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(EMAIL, "password"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getCartReturnsMappedCart() {
        existingCart();
        CartResponse response = response();
        when(mapper.toCartResponse(cart)).thenReturn(response);
        assertSame(response, service.getCart());
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void getCartReturnEmptyCartIfMissing() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        when(cartJpaRepository.save(any(Cart.class)))
                .thenAnswer(invocation -> {
                    Cart savedCart = invocation.getArgument(0);
                    savedCart.setId(2L);
                    return savedCart;
                });

        CartResponse response = response();

        when(mapper.toCartResponse(any(Cart.class)))
                .thenReturn(response);

        CartResponse result = service.getCart();

        assertSame(response, result);

        verify(cartJpaRepository).findByUserId(1L);
        verify(cartJpaRepository).save(any(Cart.class));
        verify(mapper).toCartResponse(any(Cart.class));
    }

    @Test
    void addNewItemToExistingCartAtStockLimit() {
        existingCart();
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.of(book));
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.empty());
        CartResponse response = response();
        when(mapper.toCartResponse(cart)).thenReturn(response);

        assertSame(response, service.addItem(new AddCartItemRequest(3L, 5)));
        assertEquals(1, cart.getItems().size());
        CartItem added = cart.getItems().get(0);
        assertSame(cart, added.getCart());
        assertSame(book, added.getBook());
        assertEquals(5, added.getQuantity());
        verify(cartJpaRepository).save(cart);
    }

    @Test
    void addCreatesCartWhenUserHasNone() {
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(cartJpaRepository.save(any(Cart.class))).thenAnswer(invocation -> {
            Cart saved = invocation.getArgument(0);
            saved.setId(2L);
            return saved;
        });
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.of(book));
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.empty());
        CartResponse response = response();
        when(mapper.toCartResponse(any(Cart.class))).thenReturn(response);

        assertSame(response, service.addItem(new AddCartItemRequest(3L, 1)));
        ArgumentCaptor<Cart> captor = ArgumentCaptor.forClass(Cart.class);
        verify(cartJpaRepository, times(2)).save(captor.capture());
        Cart created = captor.getValue();
        assertSame(user, created.getUser());
        assertEquals(1, created.getItems().size());
        assertSame(created, created.getItems().get(0).getCart());
    }

    @Test
    void addExistingItemIncreasesQuantityAtStockLimit() {
        existingCart();
        CartItem item = item(2);
        cart.addItem(item);
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.of(book));
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        CartResponse response = response();
        when(mapper.toCartResponse(cart)).thenReturn(response);

        assertSame(response, service.addItem(new AddCartItemRequest(3L, 3)));
        assertEquals(5, item.getQuantity());
        assertEquals(1, cart.getItems().size());
        verify(cartJpaRepository).save(cart);
    }

    @Test
    void addRejectsMissingBook() {
        existingCart();
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.empty());
        BookNotFoundException exception = assertThrows(BookNotFoundException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 1)));
        assertEquals("Book not found with id: 3", exception.getMessage());
        verifyNoInteractions(itemJpaRepository, mapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void addRejectsNewItemWhenStockInsufficient() {
        existingCart();
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.of(book));
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.empty());
        OutOfStockException exception = assertThrows(OutOfStockException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 6)));
        assertTrue(exception.getMessage().contains("Book"));
        assertTrue(cart.getItems().isEmpty());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    void addRejectsIncrementWhenCombinedQuantityExceedsStock() {
        existingCart();
        CartItem item = item(4);
        cart.addItem(item);
        when(bookJpaRepository.findById(3L)).thenReturn(Optional.of(book));
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        assertThrows(OutOfStockException.class, () -> service.addItem(new AddCartItemRequest(3L, 2)));
        assertEquals(4, item.getQuantity());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    void updateChangesQuantityAtStockLimit() {
        existingCart();
        CartItem item = item(1);
        cart.addItem(item);
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        CartResponse response = response();
        when(mapper.toCartResponse(cart)).thenReturn(response);

        assertSame(response, service.updateItem(3L, new UpdateCartItemRequest(5)));
        assertEquals(5, item.getQuantity());
        verify(cartJpaRepository).save(cart);
    }

    @Test
    void updateRejectsInsufficientStockWithoutChangingItem() {
        existingCart();
        CartItem item = item(1);
        cart.addItem(item);
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        assertThrows(OutOfStockException.class, () -> service.updateItem(3L, new UpdateCartItemRequest(6)));
        assertEquals(1, item.getQuantity());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    void updateAndRemoveRejectMissingItems() {
        existingCart();
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.empty());
        CartItemNotFoundException update = assertThrows(CartItemNotFoundException.class,
                () -> service.updateItem(3L, new UpdateCartItemRequest(1)));
        CartItemNotFoundException remove = assertThrows(CartItemNotFoundException.class,
                () -> service.removeItem(3L));
        assertEquals("Book with id 3 not found in your cart.", update.getMessage());
        assertEquals(update.getMessage(), remove.getMessage());
        verify(itemJpaRepository, never()).delete(any());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test
    void updateAndRemoveRejectMissingCart() {
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.empty());
        assertThrows(CartNotFoundException.class, () -> service.updateItem(3L, new UpdateCartItemRequest(1)));
        assertThrows(CartNotFoundException.class, () -> service.removeItem(3L));
        verifyNoInteractions(itemJpaRepository, mapper);
    }

    @Test
    void removeDeletesItemAndReturnsUpdatedCart() {
        existingCart();
        CartItem item = item(2);
        cart.addItem(item);
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        CartResponse response = response();
        when(mapper.toCartResponse(cart)).thenReturn(response);

        assertSame(response, service.removeItem(3L));
        assertTrue(cart.getItems().isEmpty());
        verify(itemJpaRepository).delete(item);
        verify(mapper).toCartResponse(cart);
    }

    @Test
    void missingUserFailsAllOperationsBeforeCartAccess() {
        when(currentUserService.getCurrentUser()).thenThrow(new UsernameNotFoundException("User not found"));
        assertEquals("User not found", assertThrows(UsernameNotFoundException.class, service::getCart).getMessage());
        assertThrows(UsernameNotFoundException.class, () -> service.addItem(new AddCartItemRequest(3L, 1)));
        assertThrows(UsernameNotFoundException.class, () -> service.updateItem(3L, new UpdateCartItemRequest(1)));
        assertThrows(UsernameNotFoundException.class, () -> service.removeItem(3L));
        verifyNoInteractions(cartJpaRepository, itemJpaRepository, bookJpaRepository, mapper);
    }

    @Test
    void repositoryFailurePropagatesWithoutMapping() {
        existingCart();
        IllegalStateException failure = new IllegalStateException("database failure");
        when(bookJpaRepository.findById(3L)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> service.addItem(new AddCartItemRequest(3L, 1))));
        verifyNoInteractions(itemJpaRepository, mapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void saveFailurePropagatesWithoutMapping() {
        existingCart();
        CartItem item = item(1);
        cart.addItem(item);
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        IllegalStateException failure = new IllegalStateException("save failure");
        when(cartJpaRepository.save(cart)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> service.updateItem(3L, new UpdateCartItemRequest(2))));
        verifyNoInteractions(mapper);
    }

    @Test
    void deleteFailurePropagatesWithoutMapping() {
        existingCart();
        CartItem item = item(1);
        cart.addItem(item);
        when(itemJpaRepository.findByCartIdAndBookId(2L, 3L)).thenReturn(Optional.of(item));
        IllegalStateException failure = new IllegalStateException("delete failure");
        doThrow(failure).when(itemJpaRepository).delete(item);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.removeItem(3L)));
        verifyNoInteractions(mapper);
    }

    @Test
    void mappingFailurePropagates() {
        existingCart();
        IllegalStateException failure = new IllegalStateException("mapping failure");
        when(mapper.toCartResponse(cart)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, service::getCart));
    }

    private void loggedIn() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
    }

    private void existingCart() {
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
    }

    private CartItem item(int quantity) {
        return CartItem.builder().cart(cart).book(book).quantity(quantity).build();
    }

    private CartResponse response() {
        return new CartResponse(2L, List.of(), 0, BigDecimal.ZERO);
    }
}