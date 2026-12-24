package com.example.bookstore.controller;

import com.example.bookstore.entity.*;
import com.example.bookstore.enums.*;
import com.example.bookstore.repo.*;
import com.example.bookstore.service.IdempotencyRecordService;
import com.example.bookstore.service.PaymentService;
import com.example.bookstore.service.RequestHashService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OrderControllerTest {

    private static final String EMAIL = "ordertest@example.com";
    private static final String PASSWORD = "Password@123";
    private static final String IDEMPOTENCY_KEY = "order-test-key-123";
    private static final String REQUEST_HASH = "order-test-hash";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private CartJpaRepository cartJpaRepository;

    @Autowired
    private CartItemJpaRepository cartItemJpaRepository;

    @Autowired
    private OrderJpaRepository orderJpaRepository;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private IdempotencyRecordService idempotencyRecordService;

    @MockitoBean
    private RequestHashService requestHashService;

    private User user;
    private Book book;
    private Cart cart;

    private Long bookId;

    @BeforeEach
    void setUp() {

        when(paymentService.processPayment(
                any(PaymentMethod.class),
                any(BigDecimal.class),
                anyString()
        )).thenReturn(true);

        when(idempotencyRecordService.findRecord(
                any(User.class),
                anyString()
        )).thenReturn(null);

        when(requestHashService.generateHash(any(), any()))
                .thenReturn(REQUEST_HASH);

        when(idempotencyRecordService.reserveKey(
                any(User.class),
                anyString(),
                anyString()
        )).thenReturn(1L);

        user = User.builder()
                .name("Order Test User")
                .email(EMAIL)
                .password(new BCryptPasswordEncoder().encode(PASSWORD))
                .role(Role.USER)
                .build();

        user = userJpaRepository.save(user);

        book = Book.builder()
                .title("Clean Code")
                .author("Robert C. Martin")
                .genre(BookGenre.values()[0])
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .build();

        book = bookJpaRepository.save(book);
        bookId = book.getId();

        cart = Cart.builder()
                .user(user)
                .build();

        cart = cartJpaRepository.save(cart);
    }

    // --------------------------------------------------
    // CHECKOUT TESTS
    // --------------------------------------------------

    @Test
    void checkout_shouldReturnCreated_whenPaymentIsSuccessful()
            throws Exception {

        addBookToCart(2);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").exists())
                .andExpect(jsonPath("$.totalAmount").value(1000.00))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.paymentMethod").value("CARD"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].bookId").value(bookId))
                .andExpect(jsonPath("$.items[0].bookTitle").value("Clean Code"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].price").value(500.00))
                .andExpect(jsonPath("$.items[0].subtotal").value(1000.00));

        assertEquals(
                1,
                orderJpaRepository.findByUserId(user.getId()).size()
        );

        Book updatedBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(8, updatedBook.getAvailableQuantity());

        Cart updatedCart = cartJpaRepository.findByUserId(user.getId())
                .orElseThrow();

        assertEquals(0, updatedCart.getItems().size());

        verify(paymentService).processPayment(
                PaymentMethod.CARD,
                new BigDecimal("1000.00"),
                IDEMPOTENCY_KEY
        );

        verify(idempotencyRecordService).reserveKey(
                user,
                IDEMPOTENCY_KEY,
                REQUEST_HASH
        );
    }

    @Test
    void checkout_shouldReturnCreated_whenUpiPaymentIsSuccessful()
            throws Exception {

        addBookToCart(1);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "UPI"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod").value("UPI"))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.totalAmount").value(500.00));
    }

    @Test
    void checkout_shouldReturnExistingOrder_whenSameIdempotencyKeyIsReused()
            throws Exception {

        addBookToCart(2);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").exists());

        Order existingOrder = orderJpaRepository
                .findByUserId(user.getId())
                .get(0);

        IdempotencyRecord completedRecord = IdempotencyRecord.builder()
                .id(1L)
                .user(user)
                .idempotencyKey(IDEMPOTENCY_KEY)
                .requestHash(REQUEST_HASH)
                .status(IdempotencyStatus.COMPLETED)
                .order(existingOrder)
                .build();

        when(idempotencyRecordService.findRecord(user, IDEMPOTENCY_KEY))
                .thenReturn(completedRecord);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(existingOrder.getId()))
                .andExpect(jsonPath("$.totalAmount").value(1000.00));

        assertEquals(
                1,
                orderJpaRepository.findByUserId(user.getId()).size()
        );

        verify(paymentService, times(1)).processPayment(
                PaymentMethod.CARD,
                new BigDecimal("1000.00"),
                IDEMPOTENCY_KEY
        );
    }

    @Test
    void checkout_shouldReturnBadRequest_whenPaymentMethodIsMissing()
            throws Exception {

        addBookToCart(1);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": null
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void checkout_shouldReturnBadRequest_whenIdempotencyKeyIsMissing()
            throws Exception {

        addBookToCart(1);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void checkout_shouldReturnBadRequest_whenCartIsEmpty()
            throws Exception {

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }


    @Test
    void checkout_shouldNotCreateOrder_whenStockIsInsufficient()
            throws Exception {

        // Add more quantity than the available stock.
        addBookToCart(11);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "paymentMethod": "CARD"
                            }
                            """))
                .andExpect(status().isConflict());

        // No order should be created.
        assertEquals(
                0,
                orderJpaRepository.findByUserId(user.getId()).size()
        );

        // Inventory should remain unchanged.
        Book updatedBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(10, updatedBook.getAvailableQuantity());

        // Payment should never be initiated.
        verify(paymentService, never()).processPayment(
                any(PaymentMethod.class),
                any(BigDecimal.class),
                anyString()
        );
    }

    @Test
    void checkout_shouldReturnPaymentFailed_whenPaymentFails()
            throws Exception {

        addBookToCart(1);

        when(paymentService.processPayment(
                any(PaymentMethod.class),
                any(BigDecimal.class),
                anyString()
        )).thenReturn(false);

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isPaymentRequired());

        List<Order> orders = orderJpaRepository.findByUserId(user.getId());

        assertEquals(1, orders.size());
        assertEquals(OrderStatus.PAYMENT_FAILED, orders.get(0).getStatus());

        Book updatedBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(10, updatedBook.getAvailableQuantity());

        verify(idempotencyRecordService).markFailed(1L);
    }

    // --------------------------------------------------
    // ORDER HISTORY TESTS
    // --------------------------------------------------

    @Test
    void getOrderHistory_shouldReturnOrdersForLoggedInUser()
            throws Exception {

        saveOrder(user, OrderStatus.PLACED);

        mockMvc.perform(get("/api/orders")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status").value("PLACED"))
                .andExpect(jsonPath("$.content[0].paymentMethod").value("CARD"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void getOrderHistory_shouldReturnEmptyPage_whenUserHasNoOrders()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.empty").value(true));
    }

    @Test
    void getOrderHistory_shouldNotReturnOtherUsersOrders()
            throws Exception {

        saveOrder(user, OrderStatus.PLACED);

        User anotherUser = User.builder()
                .name("Another User")
                .email("another@example.com")
                .password(new BCryptPasswordEncoder().encode("Password@123"))
                .role(Role.USER)
                .build();

        anotherUser = userJpaRepository.save(anotherUser);

        saveOrder(anotherUser, OrderStatus.PLACED);

        mockMvc.perform(get("/api/orders")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // --------------------------------------------------
    // ORDER HISTORY PAGINATION TESTS
    // --------------------------------------------------

    @Test
    void getOrderHistory_shouldReturnFirstPageOfOrders()
            throws Exception {

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(3));

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(2));

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(1));

        mockMvc.perform(get("/api/orders")
                        .param("page", "0")
                        .param("size", "2")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void getOrderHistory_shouldReturnSecondPageOfOrders()
            throws Exception {

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(3));

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(2));

        saveOrder(user, OrderStatus.PLACED,
                LocalDateTime.now().minusDays(1));

        mockMvc.perform(get("/api/orders")
                        .param("page", "1")
                        .param("size", "2")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void getOrderHistory_shouldReturnEmptyPageWhenPageIsOutOfRange()
            throws Exception {

        saveOrder(user, OrderStatus.PLACED);

        mockMvc.perform(get("/api/orders")
                        .param("page", "5")
                        .param("size", "2")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.empty").value(true));
    }


    @Test
    void getOrderHistory_shouldLimitPageSizeToMaximumAllowedValue()
            throws Exception {

        for (int i = 0; i < 105; i++) {
            saveOrder(
                    user,
                    OrderStatus.PLACED,
                    LocalDateTime.now().minusMinutes(i)
            );
        }

        mockMvc.perform(get("/api/orders")
                        .param("page", "0")
                        .param("size", "150")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(100)))
                .andExpect(jsonPath("$.totalElements").value(105))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(100));
    }


    @Test
    void getOrderHistory_shouldReturnBadRequestWhenPageIsNegative()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .param("page", "-1")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }


    @Test
    void getOrderHistory_shouldReturnBadRequestWhenPageSizeIsZero()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .param("size", "0")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }


    @Test
    void getOrderHistory_shouldReturnBadRequestWhenPageSizeIsNegative()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .param("size", "-5")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getOrderHistory_shouldReturnNewestOrdersFirst()
            throws Exception {

        LocalDateTime olderDate = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime newerDate = LocalDateTime.of(2026, 1, 2, 10, 0);

        saveOrder(user, OrderStatus.PLACED, olderDate);
        saveOrder(user, OrderStatus.PLACED, newerDate);

        mockMvc.perform(get("/api/orders")
                        .param("sortBy", "createdAt")
                        .param("direction", "desc")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].createdAt")
                        .value(newerDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))))
                .andExpect(jsonPath("$.content[1].createdAt")
                        .value(olderDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))));
    }


    @Test
    void getOrderHistory_shouldReturnBadRequestWhenSortFieldIsInvalid()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .param("sortBy", "invalidField")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getOrderHistory_shouldReturnBadRequestWhenSortDirectionIsInvalid()
            throws Exception {

        mockMvc.perform(get("/api/orders")
                        .param("sortBy", "createdAt")
                        .param("direction", "random")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    // --------------------------------------------------
    // CANCEL ORDER TESTS
    // --------------------------------------------------

    @Test
    void cancelOrder_shouldReturnNoContent_whenOrderIsPlaced()
            throws Exception {

        Order order = saveOrder(user, OrderStatus.PLACED);

        mockMvc.perform(delete("/api/orders/{orderId}", order.getId())
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isNoContent());

        Order updatedOrder = orderJpaRepository.findById(order.getId())
                .orElseThrow();

        assertEquals(OrderStatus.CANCELLED, updatedOrder.getStatus());
    }


    @Test
    void cancelOrder_shouldRestoreStockOnlyOnce()
            throws Exception {

        // Add two books to the cart.
        addBookToCart(2);

        // Complete checkout.
        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "paymentMethod": "CARD"
                            }
                            """))
                .andExpect(status().isCreated());

        // Verify stock was reserved during checkout.
        Book reservedBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(8, reservedBook.getAvailableQuantity());

        // Retrieve the actual persisted order.
        Order order = orderJpaRepository.findByUserId(user.getId())
                .get(0);

        // Cancel the order.
        mockMvc.perform(delete("/api/orders/{orderId}", order.getId())
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isNoContent());

        // Verify stock was restored.
        Book restoredBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(10, restoredBook.getAvailableQuantity());

        // Attempt cancellation again.
        mockMvc.perform(delete("/api/orders/{orderId}", order.getId())
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isConflict());

        // Verify stock was not restored a second time.
        Book finalBook = bookJpaRepository.findById(bookId)
                .orElseThrow();

        assertEquals(10, finalBook.getAvailableQuantity());

        Order cancelledOrder = orderJpaRepository.findById(order.getId())
                .orElseThrow();

        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());
    }

    @Test
    void cancelOrder_shouldReturnConflict_whenOrderCannotBeCancelled()
            throws Exception {

        Order order = saveOrder(user, OrderStatus.CANCELLED);

        mockMvc.perform(delete("/api/orders/{orderId}", order.getId())
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isConflict());
    }

    @Test
    void cancelOrder_shouldReturnNotFound_whenOrderDoesNotExist()
            throws Exception {

        mockMvc.perform(delete("/api/orders/{orderId}", 99999L)
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelOrder_shouldReturnNotFound_whenOrderBelongsToAnotherUser()
            throws Exception {

        User anotherUser = User.builder()
                .name("Another User")
                .email("another@example.com")
                .password(new BCryptPasswordEncoder().encode("Password@123"))
                .role(Role.USER)
                .build();

        anotherUser = userJpaRepository.save(anotherUser);

        Order anotherUsersOrder = saveOrder(
                anotherUser,
                OrderStatus.PLACED
        );

        mockMvc.perform(delete(
                        "/api/orders/{orderId}",
                        anotherUsersOrder.getId()
                )
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    // --------------------------------------------------
    // SECURITY TESTS
    // --------------------------------------------------

    @Test
    void checkout_shouldReturnUnauthorized_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(post("/api/orders/checkout")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOrderHistory_shouldReturnUnauthorized_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cancelOrder_shouldReturnUnauthorized_whenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(delete("/api/orders/{orderId}", 1L))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkout_shouldReturnUnauthorized_whenCredentialsAreInvalid()
            throws Exception {

        mockMvc.perform(post("/api/orders/checkout")
                        .with(httpBasic(EMAIL, "WrongPassword"))
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentMethod": "CARD"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private void addBookToCart(Integer quantity) {

        CartItem cartItem = CartItem.builder()
                .cart(cart)
                .book(book)
                .quantity(quantity)
                .build();

        cart.getItems().add(cartItem);

        cartItemJpaRepository.save(cartItem);
    }

    private Order saveOrder(User orderUser, OrderStatus status) {

        return saveOrder(
                orderUser,
                status,
                LocalDateTime.now()
        );
    }

    private Order saveOrder(
            User orderUser,
            OrderStatus status,
            LocalDateTime createdAt) {

        Order order = Order.builder()
                .user(orderUser)
                .status(status)
                .totalAmount(new BigDecimal("1000.00"))
                .paymentMethod(PaymentMethod.CARD)
                .build();

        // Insert first so that @PrePersist can execute normally.
        Order savedOrder = orderJpaRepository.saveAndFlush(order);

        // Set the deterministic timestamp after insertion.
        savedOrder.setCreatedAt(createdAt);

        return orderJpaRepository.saveAndFlush(savedOrder);
    }
}