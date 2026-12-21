package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
import com.example.bookstore.entity.User;
import com.example.bookstore.exception.CartNotFoundException;
import com.example.bookstore.exception.EmptyCartException;
import com.example.bookstore.exception.OrderCannotBeCancelledException;
import com.example.bookstore.exception.OrderNotFoundException;
import com.example.bookstore.exception.OutOfStockException;
import com.example.bookstore.exception.PaymentFailedException;
import com.example.bookstore.factory.OrderFactory;
import com.example.bookstore.mapper.OrderMapper;
import com.example.bookstore.repo.BookJpaRepository;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.repo.OrderJpaRepository;
import com.example.bookstore.service.CurrentUserService;
import com.example.bookstore.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {
    @Mock private OrderJpaRepository orderJpaRepository;
    @Mock private CartJpaRepository cartJpaRepository;
    @Mock private BookJpaRepository bookJpaRepository;
    @Mock private CurrentUserService currentUserService;
    @Mock private OrderMapper orderMapper;
    @Mock private PaymentService paymentService;
    @Mock private OrderFactory orderFactory;

    private OrderServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new OrderServiceImpl(orderJpaRepository, cartJpaRepository, bookJpaRepository,
                currentUserService, orderMapper, paymentService, orderFactory);
        user = User.builder().id(1L).email("reader@example.com").build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user.getEmail(), "password"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    void checkoutCreatesOrderWithSnapshotsAndClearsCart(PaymentMethod method) {
        Book first = book(10L, "First", "12.50", 5);
        Book second = book(20L, "Second", "3.25", 1);
        Cart cart = cart(item(first, 2), item(second, 1));
        OrderResponse response = mock(OrderResponse.class);
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(paymentService.processPayment(method, new BigDecimal("28.25"))).thenReturn(true);
        when(orderJpaRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(orderMapper.toOrderResponse(any(Order.class))).thenReturn(response);
        when(orderFactory.createOrder(
                user,
                method,
                new BigDecimal("28.25"),
                cart
        )).thenAnswer(invocation -> {
            Order order = Order.builder()
                    .user(user)
                    .status(OrderStatus.PLACED)
                    .paymentMethod(method)
                    .totalAmount(new BigDecimal("28.25"))
                    .createdAt(LocalDateTime.now())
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
        });

        assertSame(response, service.checkout(new CheckoutRequest(method)));

        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderJpaRepository).save(orderCaptor.capture());
        Order order = orderCaptor.getValue();
        assertSame(user, order.getUser());
        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(method, order.getPaymentMethod());
        assertEquals(new BigDecimal("28.25"), order.getTotalAmount());
        assertNotNull(order.getCreatedAt());
        assertEquals(2, order.getItems().size());
        OrderItem firstItem = order.getItems().get(0);
        assertSame(order, firstItem.getOrder());
        assertSame(first, firstItem.getBook());
        assertEquals("First", firstItem.getBookTitle());
        assertEquals(new BigDecimal("12.50"), firstItem.getPrice());
        assertEquals(2, firstItem.getQuantity());
        assertEquals("Second", order.getItems().get(1).getBookTitle());
        assertEquals(3, first.getAvailableQuantity());
        assertEquals(0, second.getAvailableQuantity());
        assertTrue(cart.getItems().isEmpty());
        verify(bookJpaRepository).save(first);
        verify(bookJpaRepository).save(second);
        verify(cartJpaRepository).save(cart);
        verify(orderMapper).toOrderResponse(order);
    }

    @Test
    void checkoutRejectsMissingCart() {
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(CartNotFoundException.class, () -> service.checkout(new CheckoutRequest(PaymentMethod.CARD)));

        verifyNoInteractions(paymentService, bookJpaRepository, orderJpaRepository, orderMapper);
    }

    @Test
    void checkoutRejectsEmptyCart() {
        loggedIn();
        Cart cart = cart();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        assertThrows(EmptyCartException.class, () -> service.checkout(new CheckoutRequest(PaymentMethod.CARD)));

        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(paymentService, bookJpaRepository, orderJpaRepository, orderMapper);
    }

    @Test
    void checkoutRejectsInsufficientStockBeforePaymentOrMutation() {
        Book available = book(10L, "Available", "10.00", 3);
        Book unavailable = book(20L, "Unavailable", "5.00", 1);
        Cart cart = cart(item(available, 2), item(unavailable, 2));
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        OutOfStockException exception = assertThrows(OutOfStockException.class,
                () -> service.checkout(new CheckoutRequest(PaymentMethod.CARD)));

        assertTrue(exception.getMessage().contains("Unavailable"));
        assertEquals(3, available.getAvailableQuantity());
        assertEquals(1, unavailable.getAvailableQuantity());
        assertEquals(2, cart.getItems().size());
        verifyNoInteractions(paymentService, bookJpaRepository, orderJpaRepository, orderMapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void checkoutRejectsFailedPaymentWithoutChangingCartOrStock() {
        Book book = book(10L, "Book", "10.00", 3);
        Cart cart = cart(item(book, 2));
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(paymentService.processPayment(PaymentMethod.UPI, new BigDecimal("20.00"))).thenReturn(false);

        assertThrows(PaymentFailedException.class, () -> service.checkout(new CheckoutRequest(PaymentMethod.UPI)));

        assertEquals(3, book.getAvailableQuantity());
        assertEquals(1, cart.getItems().size());
        verify(cartJpaRepository, never()).save(any());
        verifyNoInteractions(bookJpaRepository, orderJpaRepository, orderMapper);
    }

    @Test
    void checkoutPropagatesPaymentExceptionWithoutChangingCartOrStock() {
        Book book = book(10L, "Book", "10.00", 3);
        Cart cart = cart(item(book, 2));
        loggedIn();
        when(cartJpaRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(paymentService.processPayment(any(), any())).thenThrow(new IllegalArgumentException("Unsupported payment"));

        assertThrows(IllegalArgumentException.class, () -> service.checkout(new CheckoutRequest(PaymentMethod.CARD)));

        assertEquals(3, book.getAvailableQuantity());
        assertEquals(1, cart.getItems().size());
        verifyNoInteractions(bookJpaRepository, orderJpaRepository, orderMapper);
        verify(cartJpaRepository, never()).save(any());
    }

    @Test
    void orderHistoryMapsOnlyOrdersReturnedForCurrentUser() {
        Order first = Order.builder().id(1L).build();
        Order second = Order.builder().id(2L).build();
        OrderResponse firstResponse = mock(OrderResponse.class);
        OrderResponse secondResponse = mock(OrderResponse.class);
        loggedIn();
        when(orderJpaRepository.findByUserId(1L)).thenReturn(List.of(first, second));
        when(orderMapper.toOrderResponse(first)).thenReturn(firstResponse);
        when(orderMapper.toOrderResponse(second)).thenReturn(secondResponse);

        assertEquals(List.of(firstResponse, secondResponse), service.getOrderHistory());
        verify(orderJpaRepository).findByUserId(1L);
    }

    @Test
    void orderHistoryReturnsEmptyList() {
        loggedIn();
        when(orderJpaRepository.findByUserId(1L)).thenReturn(List.of());

        assertTrue(service.getOrderHistory().isEmpty());
        verifyNoInteractions(orderMapper);
    }

    @Test
    void cancelRestoresEachBookAndChangesStatus() {
        Book first = book(10L, "First", "10.00", 3);
        Book second = book(20L, "Second", "5.00", 0);
        Order order = Order.builder().id(42L).user(user).status(OrderStatus.PLACED)
                .items(List.of(OrderItem.builder().book(first).quantity(2).build(),
                        OrderItem.builder().book(second).quantity(1).build())).build();
        loggedIn();
        when(orderJpaRepository.findByIdAndUserId(42L, 1L)).thenReturn(Optional.of(order));

        service.cancelOrder(42L);

        assertEquals(5, first.getAvailableQuantity());
        assertEquals(1, second.getAvailableQuantity());
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(bookJpaRepository).save(first);
        verify(bookJpaRepository).save(second);
        verify(orderJpaRepository).save(order);
    }

    @Test
    void cancelRejectsMissingOrOtherUsersOrder() {
        loggedIn();
        when(orderJpaRepository.findByIdAndUserId(42L, 1L)).thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class, () -> service.cancelOrder(42L));
        verify(orderJpaRepository, never()).save(any());
        verifyNoInteractions(bookJpaRepository);
    }

    @Test
    void cancelRejectsAlreadyCancelledOrderWithoutRestocking() {
        Book book = book(10L, "Book", "10.00", 3);
        Order order = Order.builder().status(OrderStatus.CANCELLED)
                .items(List.of(OrderItem.builder().book(book).quantity(2).build())).build();
        loggedIn();
        when(orderJpaRepository.findByIdAndUserId(42L, 1L)).thenReturn(Optional.of(order));

        assertThrows(OrderCannotBeCancelledException.class, () -> service.cancelOrder(42L));
        assertEquals(3, book.getAvailableQuantity());
        verify(orderJpaRepository, never()).save(any());
        verifyNoInteractions(bookJpaRepository);
    }

    @Test
    void missingAuthenticatedUserFailsBeforeAccessingOrdersOrCart() {
        when(currentUserService.getCurrentUser()).thenThrow(new UsernameNotFoundException("User not found"));

        assertThrows(UsernameNotFoundException.class, () -> service.checkout(new CheckoutRequest(PaymentMethod.CARD)));
        assertThrows(UsernameNotFoundException.class, () -> service.getOrderHistory());
        assertThrows(UsernameNotFoundException.class, () -> service.cancelOrder(42L));
        verifyNoInteractions(cartJpaRepository, orderJpaRepository, bookJpaRepository, paymentService, orderMapper);
    }

    private void loggedIn() {
        when(currentUserService.getCurrentUser()).thenReturn(user);
    }

    private Book book(Long id, String title, String price, int stock) {
        return Book.builder().id(id).title(title).price(new BigDecimal(price)).availableQuantity(stock).build();
    }

    private CartItem item(Book book, int quantity) {
        return CartItem.builder().book(book).quantity(quantity).build();
    }

    private Cart cart(CartItem... items) {
        return Cart.builder().user(user).items(new ArrayList<>(List.of(items))).build();
    }
}