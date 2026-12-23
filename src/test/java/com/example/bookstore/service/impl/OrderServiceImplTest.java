
package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.entity.IdempotencyRecord;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.IdempotencyStatus;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.enums.PaymentMethod;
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
import com.example.bookstore.service.IdempotencyRecordService;
import com.example.bookstore.service.PaymentService;
import com.example.bookstore.service.RequestHashService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.server.ResponseStatusException;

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

    private static final String IDEMPOTENCY_KEY = "test-key-123";
    private static final String REQUEST_HASH = "test-request-hash";

    @Mock
    private OrderJpaRepository orderJpaRepository;

    @Mock
    private CartJpaRepository cartJpaRepository;

    @Mock
    private BookJpaRepository bookJpaRepository;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private PaymentService paymentService;

    @Mock
    private OrderFactory orderFactory;

    @Mock
    private IdempotencyRecordService idempotencyRecordService;

    @Mock
    private RequestHashService requestHashService;

    private OrderServiceImpl service;
    private User user;

    @BeforeEach
    void setUp() {

        service = new OrderServiceImpl(
                orderJpaRepository,
                cartJpaRepository,
                bookJpaRepository,
                currentUserService,
                orderMapper,
                paymentService,
                orderFactory,
                idempotencyRecordService,
                requestHashService
        );

        user = User.builder()
                .id(1L)
                .email("reader@example.com")
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        user.getEmail(),
                        "password"
                )
        );
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------
    // CHECKOUT TESTS
    // ---------------------------------------------------------

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    void checkoutCreatesOrderWithSnapshotsAndClearsCart(
            PaymentMethod method) {

        Book first = book(10L, "First", "12.50", 5);
        Book second = book(20L, "Second", "3.25", 1);

        Cart cart = cart(item(first, 2), item(second, 1));

        OrderResponse response = mock(OrderResponse.class);

        loggedIn();
        prepareNewCheckout(cart);

        when(paymentService.processPayment(
                method,
                new BigDecimal("28.25"),
                IDEMPOTENCY_KEY
        )).thenReturn(true);

        when(orderJpaRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(orderMapper.toOrderResponse(any(Order.class)))
                .thenReturn(response);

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

        assertSame(
                response,
                service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(method)
                )
        );

        ArgumentCaptor<Order> orderCaptor =
                ArgumentCaptor.forClass(Order.class);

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

        verify(cartJpaRepository).save(cart);

        InOrder inOrder = inOrder(bookJpaRepository);

        inOrder.verify(bookJpaRepository).findByIdForUpdate(10L);
        inOrder.verify(bookJpaRepository).findByIdForUpdate(20L);

        verify(paymentService).processPayment(
                method,
                new BigDecimal("28.25"),
                IDEMPOTENCY_KEY
        );

        verify(idempotencyRecordService).reserveKey(
                user,
                IDEMPOTENCY_KEY,
                REQUEST_HASH
        );

        verify(idempotencyRecordService).markCompleted(
                1L,
                order
        );

        verify(idempotencyRecordService, never()).markFailed(anyLong());

        verify(orderMapper).toOrderResponse(order);
    }

    @Test
    void checkoutRejectsMissingCart() {

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                CartNotFoundException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        verifyNoInteractions(
                paymentService,
                bookJpaRepository,
                orderJpaRepository,
                orderMapper,
                idempotencyRecordService,
                requestHashService
        );
    }

    @Test
    void checkoutRejectsEmptyCart() {

        loggedIn();

        Cart cart = cart();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(null);

        assertThrows(
                EmptyCartException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        verify(cartJpaRepository, never()).save(any());

        verifyNoInteractions(
                paymentService,
                bookJpaRepository,
                orderJpaRepository,
                orderMapper,
                requestHashService
        );

        verify(idempotencyRecordService, never()).reserveKey(
                any(),
                anyString(),
                anyString()
        );
    }

    @Test
    void checkoutRejectsInsufficientStockBeforePaymentOrMutation() {

        Book available = book(10L, "Available", "10.00", 3);
        Book unavailable = book(20L, "Unavailable", "5.00", 1);

        Cart cart = cart(
                item(available, 2),
                item(unavailable, 2)
        );

        loggedIn();
        prepareNewCheckout(cart);

        OutOfStockException exception = assertThrows(
                OutOfStockException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertTrue(exception.getMessage().contains("Unavailable"));

        assertEquals(3, available.getAvailableQuantity());
        assertEquals(1, unavailable.getAvailableQuantity());

        assertEquals(2, cart.getItems().size());

        InOrder inOrder = inOrder(bookJpaRepository);

        inOrder.verify(bookJpaRepository).findByIdForUpdate(10L);
        inOrder.verify(bookJpaRepository).findByIdForUpdate(20L);

        verifyNoInteractions(
                paymentService,
                orderJpaRepository,
                orderMapper
        );

        verify(cartJpaRepository, never()).save(any());

        verify(idempotencyRecordService).markFailed(1L);
    }

    @Test
    void checkoutRejectsFailedPaymentWithoutChangingCartOrStock() {

        Book book = book(10L, "Book", "10.00", 3);
        Cart cart = cart(item(book, 2));

        loggedIn();
        prepareNewCheckout(cart);

        when(paymentService.processPayment(
                PaymentMethod.UPI,
                new BigDecimal("20.00"),
                IDEMPOTENCY_KEY
        )).thenReturn(false);

        assertThrows(
                PaymentFailedException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.UPI)
                )
        );

        assertEquals(3, book.getAvailableQuantity());
        assertEquals(1, cart.getItems().size());

        verify(bookJpaRepository).findByIdForUpdate(10L);

        verify(cartJpaRepository, never()).save(any());

        verifyNoInteractions(
                orderJpaRepository,
                orderMapper
        );

        verify(idempotencyRecordService).markFailed(1L);
    }

    @Test
    void checkoutPropagatesPaymentExceptionWithoutChangingCartOrStock() {

        Book book = book(10L, "Book", "10.00", 3);
        Cart cart = cart(item(book, 2));

        loggedIn();
        prepareNewCheckout(cart);

        when(paymentService.processPayment(
                any(),
                any(),
                anyString()
        )).thenThrow(
                new IllegalArgumentException("Unsupported payment")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertEquals(3, book.getAvailableQuantity());
        assertEquals(1, cart.getItems().size());

        verify(bookJpaRepository).findByIdForUpdate(10L);

        verify(cartJpaRepository, never()).save(any());

        verifyNoInteractions(
                orderJpaRepository,
                orderMapper
        );

        verify(idempotencyRecordService).markFailed(1L);
    }

    @Test
    void checkoutRejectsMissingIdempotencyKey() {

        assertThrows(
                ResponseStatusException.class,
                () -> service.checkout(
                        " ",
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        verifyNoInteractions(
                currentUserService,
                cartJpaRepository,
                idempotencyRecordService,
                requestHashService,
                paymentService
        );
    }

    // ---------------------------------------------------------
    // IDEMPOTENCY TESTS
    // ---------------------------------------------------------

    @Test
    void checkoutReturnsExistingOrderWhenSameKeyIsUsedAgain() {

        CheckoutRequest request = new CheckoutRequest(PaymentMethod.CARD);

        Order existingOrder = Order.builder()
                .id(100L)
                .user(user)
                .paymentMethod(PaymentMethod.CARD)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("20.00"))
                .build();

        IdempotencyRecord record = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.COMPLETED)
                .order(existingOrder)
                .build();

        OrderResponse response = mock(OrderResponse.class);

        Cart emptyCart = cart();

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(emptyCart));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(record);

        when(orderJpaRepository.findById(100L))
                .thenReturn(Optional.of(existingOrder));

        when(orderMapper.toOrderResponse(existingOrder))
                .thenReturn(response);

        assertSame(response, service.checkout(IDEMPOTENCY_KEY, request));

        verify(orderJpaRepository).findById(100L);

        verifyNoInteractions(
                paymentService,
                bookJpaRepository
        );

        verify(idempotencyRecordService, never()).reserveKey(
                any(),
                anyString(),
                anyString()
        );

        verify(idempotencyRecordService, never()).markCompleted(
                anyLong(),
                any()
        );
    }

    @Test
    void checkoutRejectsRequestWhenSameKeyIsAlreadyProcessing() {

        IdempotencyRecord record = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.PROCESSING)
                .build();

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart()));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(record);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verifyNoInteractions(paymentService, orderJpaRepository);
    }

    @Test
    void checkoutRejectsRequestWhenPreviousAttemptFailed() {

        IdempotencyRecord record = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.FAILED)
                .build();

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart()));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(record);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verifyNoInteractions(paymentService, orderJpaRepository);
    }

    @Test
    void checkoutRejectsDifferentRequestWithSameIdempotencyKey() {

        Book book = book(10L, "Book", "10.00", 3);
        Cart cart = cart(item(book, 2));

        Order existingOrder = Order.builder()
                .id(100L)
                .user(user)
                .paymentMethod(PaymentMethod.CARD)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("20.00"))
                .build();

        IdempotencyRecord record = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash("original-hash")
                .status(IdempotencyStatus.COMPLETED)
                .order(existingOrder)
                .build();

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(record);

        when(requestHashService.generateHash(any(), any()))
                .thenReturn("different-hash");

        when(orderJpaRepository.findById(100L))
                .thenReturn(Optional.of(existingOrder));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verifyNoInteractions(paymentService);
    }

    @Test
    void checkoutRejectsDifferentPaymentMethodWithSameIdempotencyKey() {

        Order existingOrder = Order.builder()
                .id(100L)
                .user(user)
                .paymentMethod(PaymentMethod.CARD)
                .status(OrderStatus.PLACED)
                .totalAmount(new BigDecimal("20.00"))
                .build();

        IdempotencyRecord record = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.COMPLETED)
                .order(existingOrder)
                .build();

        loggedIn();

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart()));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(record);

        when(orderJpaRepository.findById(100L))
                .thenReturn(Optional.of(existingOrder));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.UPI)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        verifyNoInteractions(paymentService);
    }

    // ---------------------------------------------------------
    // ORDER HISTORY PAGINATION TESTS
    // ---------------------------------------------------------

    @Test
    void orderHistoryMapsOnlyOrdersReturnedForCurrentUser() {

        Order first = Order.builder().id(1L).build();
        Order second = Order.builder().id(2L).build();

        OrderResponse firstResponse = mock(OrderResponse.class);
        OrderResponse secondResponse = mock(OrderResponse.class);

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderPage = new PageImpl<>(
                List.of(first, second),
                pageable,
                2
        );

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(orderPage);

        when(orderMapper.toOrderResponse(first))
                .thenReturn(firstResponse);

        when(orderMapper.toOrderResponse(second))
                .thenReturn(secondResponse);

        Page<OrderResponse> result = service.getOrderHistory(pageable);

        assertEquals(2, result.getContent().size());
        assertEquals(List.of(firstResponse, secondResponse), result.getContent());
        assertEquals(2, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertTrue(result.isFirst());
        assertTrue(result.isLast());

        verify(orderJpaRepository).findByUserId(1L, pageable);
        verify(orderMapper).toOrderResponse(first);
        verify(orderMapper).toOrderResponse(second);
    }

    @Test
    void orderHistoryReturnsEmptyPage() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Order> emptyPage = new PageImpl<>(
                List.of(),
                pageable,
                0
        );

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(emptyPage);

        Page<OrderResponse> result = service.getOrderHistory(pageable);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());

        verify(orderJpaRepository).findByUserId(1L, pageable);
        verifyNoInteractions(orderMapper);
    }

    @Test
    void orderHistoryReturnsFirstPage() {

        Order first = Order.builder().id(1L).build();
        Order second = Order.builder().id(2L).build();
        Order third = Order.builder().id(3L).build();

        Pageable pageable = PageRequest.of(
                0,
                2,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderPage = new PageImpl<>(
                List.of(first, second),
                pageable,
                3
        );

        OrderResponse firstResponse = mock(OrderResponse.class);
        OrderResponse secondResponse = mock(OrderResponse.class);

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(orderPage);

        when(orderMapper.toOrderResponse(first))
                .thenReturn(firstResponse);

        when(orderMapper.toOrderResponse(second))
                .thenReturn(secondResponse);

        Page<OrderResponse> result = service.getOrderHistory(pageable);

        assertEquals(2, result.getContent().size());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertEquals(0, result.getNumber());
        assertEquals(2, result.getSize());
        assertTrue(result.isFirst());
        assertFalse(result.isLast());

        verify(orderJpaRepository).findByUserId(1L, pageable);
    }

    @Test
    void orderHistoryReturnsSecondPage() {

        Order third = Order.builder().id(3L).build();

        Pageable pageable = PageRequest.of(
                1,
                2,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<Order> orderPage = new PageImpl<>(
                List.of(third),
                pageable,
                3
        );

        OrderResponse thirdResponse = mock(OrderResponse.class);

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(orderPage);

        when(orderMapper.toOrderResponse(third))
                .thenReturn(thirdResponse);

        Page<OrderResponse> result = service.getOrderHistory(pageable);

        assertEquals(1, result.getContent().size());
        assertEquals(thirdResponse, result.getContent().get(0));
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertEquals(1, result.getNumber());
        assertEquals(2, result.getSize());
        assertFalse(result.isFirst());
        assertTrue(result.isLast());

        verify(orderJpaRepository).findByUserId(1L, pageable);
    }

    @Test
    void orderHistoryReturnsEmptyPageWhenPageIsOutOfRange() {

        Pageable pageable = PageRequest.of(5, 2);

        Page<Order> orderPage = new PageImpl<>(
                List.of(),
                pageable,
                3
        );

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(orderPage);

        Page<OrderResponse> result = service.getOrderHistory(pageable);

        assertTrue(result.isEmpty());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertEquals(5, result.getNumber());

        verify(orderJpaRepository).findByUserId(1L, pageable);
        verifyNoInteractions(orderMapper);
    }

    @Test
    void orderHistoryUsesRequestedSorting() {

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by(Sort.Direction.ASC, "createdAt")
        );

        Page<Order> orderPage = new PageImpl<>(
                List.of(),
                pageable,
                0
        );

        loggedIn();

        when(orderJpaRepository.findByUserId(1L, pageable))
                .thenReturn(orderPage);

        service.getOrderHistory(pageable);

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(orderJpaRepository).findByUserId(
                eq(1L),
                pageableCaptor.capture()
        );

        Pageable capturedPageable = pageableCaptor.getValue();

        assertEquals(0, capturedPageable.getPageNumber());
        assertEquals(10, capturedPageable.getPageSize());
        assertEquals(
                Sort.Direction.ASC,
                capturedPageable.getSort()
                        .getOrderFor("createdAt")
                        .getDirection()
        );
    }

    // ---------------------------------------------------------
    // ORDER CANCELLATION TESTS
    // ---------------------------------------------------------

    @Test
    void cancelRestoresEachBookAndChangesStatus() {

        Book first = book(10L, "First", "10.00", 3);
        Book second = book(20L, "Second", "5.00", 0);

        Order order = Order.builder()
                .id(42L)
                .user(user)
                .status(OrderStatus.PLACED)
                .items(List.of(
                        OrderItem.builder()
                                .book(first)
                                .quantity(2)
                                .build(),
                        OrderItem.builder()
                                .book(second)
                                .quantity(1)
                                .build()
                ))
                .build();

        loggedIn();

        when(orderJpaRepository.findByIdAndUserId(42L, 1L))
                .thenReturn(Optional.of(order));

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

        when(orderJpaRepository.findByIdAndUserId(42L, 1L))
                .thenReturn(Optional.empty());

        assertThrows(
                OrderNotFoundException.class,
                () -> service.cancelOrder(42L)
        );

        verify(orderJpaRepository, never()).save(any());
        verifyNoInteractions(bookJpaRepository);
    }

    @Test
    void cancelRejectsAlreadyCancelledOrderWithoutRestocking() {

        Book book = book(10L, "Book", "10.00", 3);

        Order order = Order.builder()
                .status(OrderStatus.CANCELLED)
                .items(List.of(
                        OrderItem.builder()
                                .book(book)
                                .quantity(2)
                                .build()
                ))
                .build();

        loggedIn();

        when(orderJpaRepository.findByIdAndUserId(42L, 1L))
                .thenReturn(Optional.of(order));

        assertThrows(
                OrderCannotBeCancelledException.class,
                () -> service.cancelOrder(42L)
        );

        assertEquals(3, book.getAvailableQuantity());

        verify(orderJpaRepository, never()).save(any());
        verifyNoInteractions(bookJpaRepository);
    }

    // ---------------------------------------------------------
    // AUTHENTICATION TESTS
    // ---------------------------------------------------------

    @Test
    void missingAuthenticatedUserFailsBeforeAccessingOrdersOrCart() {

        when(currentUserService.getCurrentUser())
                .thenThrow(
                        new UsernameNotFoundException("User not found")
                );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.checkout(
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(PaymentMethod.CARD)
                )
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.getOrderHistory(PageRequest.of(0, 10))
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.cancelOrder(42L)
        );

        verifyNoInteractions(
                cartJpaRepository,
                orderJpaRepository,
                bookJpaRepository,
                paymentService,
                orderMapper,
                idempotencyRecordService,
                requestHashService
        );
    }

    // ---------------------------------------------------------
    // HELPER METHODS
    // ---------------------------------------------------------

    private void loggedIn() {
        when(currentUserService.getCurrentUser())
                .thenReturn(user);
    }


    private void prepareNewCheckout(Cart cart) {

        when(cartJpaRepository.findByUserId(1L))
                .thenReturn(Optional.of(cart));

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(null);

        when(requestHashService.generateHash(any(), any()))
                .thenReturn(REQUEST_HASH);

        when(idempotencyRecordService.reserveKey(
                user,
                IDEMPOTENCY_KEY,
                REQUEST_HASH
        )).thenReturn(1L);

        when(bookJpaRepository.findByIdForUpdate(anyLong()))
                .thenAnswer(invocation -> {

                    Long bookId = invocation.getArgument(0);

                    return cart.getItems()
                            .stream()
                            .map(CartItem::getBook)
                            .filter(book -> book.getId().equals(bookId))
                            .findFirst();
                });
    }

    private Book book(
            Long id,
            String title,
            String price,
            int stock) {

        return Book.builder()
                .id(id)
                .title(title)
                .price(new BigDecimal(price))
                .availableQuantity(stock)
                .build();
    }

    private CartItem item(Book book, int quantity) {

        return CartItem.builder()
                .book(book)
                .quantity(quantity)
                .build();
    }

    private Cart cart(CartItem... items) {

        return Cart.builder()
                .user(user)
                .items(new ArrayList<>(List.of(items)))
                .build();
    }
}