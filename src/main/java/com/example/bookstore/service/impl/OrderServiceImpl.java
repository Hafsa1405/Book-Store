package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.*;
import com.example.bookstore.enums.IdempotencyStatus;
import com.example.bookstore.enums.OrderStatus;
import com.example.bookstore.exception.*;
import com.example.bookstore.factory.OrderFactory;
import com.example.bookstore.mapper.OrderMapper;
import com.example.bookstore.repo.BookJpaRepository;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.repo.OrderJpaRepository;
import com.example.bookstore.service.CurrentUserService;
import com.example.bookstore.service.IdempotencyRecordService;
import com.example.bookstore.service.OrderService;
import com.example.bookstore.service.PaymentService;
import com.example.bookstore.service.RequestHashService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderJpaRepository orderJpaRepository;
    private final CartJpaRepository cartJpaRepository;
    private final BookJpaRepository bookJpaRepository;
    private final CurrentUserService currentUserService;
    private final OrderMapper orderMapper;
    private final PaymentService paymentService;
    private final OrderFactory orderFactory;
    private final IdempotencyRecordService idempotencyRecordService;
    private final RequestHashService requestHashService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public OrderResponse checkout(String idempotencyKey, CheckoutRequest request) {

        validateIdempotencyKey(idempotencyKey);

        User user = currentUserService.getCurrentUser();

        log.info("Checkout initiated for user ID: {}", user.getId());

        Cart initialCart = getCart(user);

        // Check for an existing request before validating the cart.
        // A completed checkout may already have cleared the cart.
        IdempotencyRecord existingRecord =
                idempotencyRecordService.findRecord(user, idempotencyKey);

        if (existingRecord != null) {
            return handleDuplicateRequest(request, initialCart, existingRecord);
        }

        validateCartNotEmpty(initialCart);

        Map<Long, Integer> checkoutSnapshot =
                createCheckoutSnapshot(initialCart);

        String requestHash =
                requestHashService.generateHash(request, initialCart);

        Long recordId;

        try {
            recordId = reserveIdempotencyKey(
                    user,
                    idempotencyKey,
                    requestHash
            );
        } catch (DataIntegrityViolationException e) {

            // Another request may have reserved the same key
            // between our initial lookup and reservation.
            IdempotencyRecord duplicate =
                    idempotencyRecordService.findRecord(user, idempotencyKey);

            if (duplicate == null) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Checkout request is already being processed"
                );
            }

            return handleDuplicateRequest(request, initialCart, duplicate);
        }

        Order reservedOrder = reserveStockAndCreateOrder(
                user,
                request,
                checkoutSnapshot,
                recordId
        );

        processPaymentOrCompensate(
                request,
                reservedOrder,
                idempotencyKey,
                user.getId(),
                recordId
        );

        return finalizeSuccessfulCheckout(
                reservedOrder,
                user,
                checkoutSnapshot,
                recordId
        );
    }

    // --------------------------------------------------
    // Checkout validation and idempotency
    // --------------------------------------------------

    private void validateIdempotencyKey(String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency key is required"
            );
        }
    }

    private Long reserveIdempotencyKey(
            User user,
            String idempotencyKey,
            String requestHash) {

        return idempotencyRecordService.reserveKey(
                user,
                idempotencyKey,
                requestHash
        );
    }

    private OrderResponse handleDuplicateRequest(
            CheckoutRequest request,
            Cart cart,
            IdempotencyRecord existingRecord) {

        if (existingRecord.getStatus() == IdempotencyStatus.PROCESSING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Checkout request is already being processed"
            );
        }

        if (existingRecord.getStatus() == IdempotencyStatus.FAILED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Previous checkout attempt failed. Please use a new idempotency key."
            );
        }

        if (existingRecord.getOrder() == null) {
            throw new IllegalStateException(
                    "Completed idempotency record has no associated order"
            );
        }

        Order existingOrder = orderJpaRepository
                .findById(existingRecord.getOrder().getId())
                .orElseThrow(() -> new IllegalStateException("Order not found"));

        if (!existingOrder.getPaymentMethod().equals(request.paymentMethod())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key was already used with a different request"
            );
        }

        // If the cart is empty, this can be a retry of the original
        // completed checkout. Otherwise, validate the request hash.
        if (!cart.getItems().isEmpty()) {

            String requestHash =
                    requestHashService.generateHash(request, cart);

            if (!existingRecord.getRequestHash().equals(requestHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with a different request"
                );
            }
        }

        log.info(
                "Returning existing order for idempotency key. Order ID: {}",
                existingOrder.getId()
        );

        return orderMapper.toOrderResponse(existingOrder);
    }

    private Map<Long, Integer> createCheckoutSnapshot(Cart cart) {

        Map<Long, Integer> snapshot = new LinkedHashMap<>();

        for (CartItem item : cart.getItems()) {

            Long bookId = item.getBook().getId();

            if (snapshot.putIfAbsent(bookId, item.getQuantity()) != null) {
                throw new IllegalStateException(
                        "Duplicate book found in cart: " + bookId
                );
            }
        }

        return snapshot;
    }

    // --------------------------------------------------
    // Stock reservation and pending order creation
    // --------------------------------------------------

    private Order reserveStockAndCreateOrder(
            User user,
            CheckoutRequest request,
            Map<Long, Integer> checkoutSnapshot,
            Long recordId) {

        try {

            return executeInTransaction(() -> {

                List<Book> lockedBooks =
                        lockBooksForCheckout(checkoutSnapshot);

                Map<Long, Book> bookMap =
                        validateStockAvailability(checkoutSnapshot, lockedBooks);

                BigDecimal totalAmount =
                        calculateTotalAmount(checkoutSnapshot, bookMap);

                Order order = orderFactory.createOrder(
                        user,
                        request.paymentMethod(),
                        totalAmount,
                        checkoutSnapshot,
                        bookMap
                );

                updateBookStock(checkoutSnapshot, bookMap);

                Order savedOrder = orderJpaRepository.save(order);

                idempotencyRecordService.associateOrder(
                        recordId,
                        savedOrder
                );

                log.info(
                        "Stock reserved and pending order created. Order ID: {}",
                        savedOrder.getId()
                );

                return savedOrder;
            });

        } catch (RuntimeException e) {

            // The reservation transaction has rolled back.
            // Mark the idempotency record as failed separately.
            idempotencyRecordService.markFailed(recordId);

            throw e;
        }
    }

    private List<Book> lockBooksForCheckout(
            Map<Long, Integer> checkoutSnapshot) {

        List<Long> bookIds = checkoutSnapshot.keySet()
                .stream()
                .sorted()
                .toList();

        return lockBooksByIds(bookIds);
    }

    private List<Book> lockBooksByIds(List<Long> bookIds) {

        List<Book> lockedBooks = new ArrayList<>();

        for (Long bookId : bookIds) {

            bookJpaRepository.findByIdForUpdate(bookId)
                    .ifPresent(lockedBooks::add);
        }

        return lockedBooks;
    }

    private Map<Long, Book> validateStockAvailability(
            Map<Long, Integer> checkoutSnapshot,
            List<Book> lockedBooks) {

        Map<Long, Book> bookMap = lockedBooks.stream()
                .collect(Collectors.toMap(
                        Book::getId,
                        Function.identity()
                ));

        for (Map.Entry<Long, Integer> entry : checkoutSnapshot.entrySet()) {

            Book book = bookMap.get(entry.getKey());

            if (book == null) {
                throw new BookNotFoundException(
                        "Book not found: " + entry.getKey()
                );
            }

            if (book.getAvailableQuantity() < entry.getValue()) {
                throw new OutOfStockException(
                        "Insufficient stock for book: " + book.getTitle()
                );
            }
        }

        return bookMap;
    }

    private BigDecimal calculateTotalAmount(
            Map<Long, Integer> checkoutSnapshot,
            Map<Long, Book> bookMap) {

        return checkoutSnapshot.entrySet()
                .stream()
                .map(entry -> {

                    Book book = bookMap.get(entry.getKey());

                    return book.getPrice().multiply(
                            BigDecimal.valueOf(entry.getValue())
                    );
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void updateBookStock(
            Map<Long, Integer> checkoutSnapshot,
            Map<Long, Book> bookMap) {

        for (Map.Entry<Long, Integer> entry : checkoutSnapshot.entrySet()) {

            Book book = bookMap.get(entry.getKey());

            book.setAvailableQuantity(
                    book.getAvailableQuantity() - entry.getValue()
            );

            log.info("Stock reserved for book ID: {}", book.getId());
        }
    }

    private void processPaymentOrCompensate(
            CheckoutRequest request,
            Order reservedOrder,
            String idempotencyKey,
            Long userId,
            Long recordId) {

        try {

            // Important: this call happens outside a database transaction.
            processPayment(
                    request,
                    reservedOrder.getTotalAmount(),
                    idempotencyKey
            );

        } catch (PaymentFailedException e) {

            compensateFailedPayment(
                    reservedOrder.getId(),
                    userId,
                    recordId
            );

            throw e;
        }
    }

    private void processPayment(
            CheckoutRequest request,
            BigDecimal totalAmount,
            String idempotencyKey) {

        log.info("Processing payment. Amount: {}", totalAmount);

        boolean paymentSuccessful = paymentService.processPayment(
                request.paymentMethod(),
                totalAmount,
                idempotencyKey
        );

        if (!paymentSuccessful) {
            throw new PaymentFailedException("Payment failed");
        }
    }

    private void compensateFailedPayment(
            Long orderId,
            Long userId,
            Long recordId) {

        executeInTransaction(() -> {

            Order order = orderJpaRepository
                    .findByIdAndUserId(orderId, userId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Order not found during payment compensation"
                    ));

            if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Order is not pending payment"
                );
            }

            List<Long> bookIds = order.getItems()
                    .stream()
                    .map(item -> item.getBook().getId())
                    .distinct()
                    .sorted()
                    .toList();

            List<Book> lockedBooks = lockBooksByIds(bookIds);

            Map<Long, Book> bookMap = lockedBooks.stream()
                    .collect(Collectors.toMap(
                            Book::getId,
                            Function.identity()
                    ));

            for (OrderItem item : order.getItems()) {

                Book book = bookMap.get(item.getBook().getId());

                if (book == null) {
                    throw new BookNotFoundException(
                            "Book not found during stock restoration"
                    );
                }

                book.setAvailableQuantity(
                        book.getAvailableQuantity() + item.getQuantity()
                );
            }

            order.setStatus(OrderStatus.PAYMENT_FAILED);

            idempotencyRecordService.markFailed(recordId);

            log.info(
                    "Payment failed. Stock restored and order marked failed. Order ID: {}",
                    orderId
            );

            return null;
        });
    }

    private OrderResponse finalizeSuccessfulCheckout(
            Order reservedOrder,
            User user,
            Map<Long, Integer> checkoutSnapshot,
            Long recordId) {

        try {

            return executeInTransaction(() -> {

                Order order = orderJpaRepository
                        .findByIdAndUserId(
                                reservedOrder.getId(),
                                user.getId()
                        )
                        .orElseThrow(() -> new IllegalStateException(
                                "Reserved order not found"
                        ));

                if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
                    throw new IllegalStateException(
                            "Order is not pending payment"
                    );
                }

                order.setStatus(OrderStatus.PLACED);

                Cart currentCart = getCart(user);

                clearCartIfUnchanged(
                        currentCart,
                        checkoutSnapshot
                );

                idempotencyRecordService.markCompleted(
                        recordId,
                        order
                );

                log.info(
                        "Payment successful and order finalized. Order ID: {}",
                        order.getId()
                );

                return orderMapper.toOrderResponse(order);
            });

        } catch (RuntimeException e) {

            // Payment has already succeeded. Do not restore stock here,
            // because the customer may already have been charged.
            log.error(
                    "Payment succeeded but order finalization failed. " +
                            "Order ID: {}. Reconciliation may be required.",
                    reservedOrder.getId(),
                    e
            );

            throw e;
        }
    }

    private void clearCartIfUnchanged(
            Cart currentCart,
            Map<Long, Integer> checkoutSnapshot) {

        Map<Long, Integer> currentCartSnapshot =
                createCheckoutSnapshot(currentCart);

        if (!currentCartSnapshot.equals(checkoutSnapshot)) {

            log.info(
                    "Cart changed during checkout. Preserving current cart. Cart ID: {}",
                    currentCart.getId()
            );

            return;
        }

        currentCart.getItems().clear();

        cartJpaRepository.save(currentCart);

        log.info(
                "Cart cleared after successful checkout. Cart ID: {}",
                currentCart.getId()
        );
    }

    private <T> T executeInTransaction(
            java.util.function.Supplier<T> operation) {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        return transactionTemplate.execute(
                status -> operation.get()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrderHistory(Pageable pageable) {

        User user = currentUserService.getCurrentUser();

        return orderJpaRepository
                .findByUserId(user.getId(), pageable)
                .map(orderMapper::toOrderResponse);
    }

    @Override
    @Transactional
    public void cancelOrder(Long orderId) {

        User user = currentUserService.getCurrentUser();

        Order order = orderJpaRepository
                .findByIdAndUserIdWithLock(orderId, user.getId())
                .orElseThrow(() -> new OrderNotFoundException(
                        "Order not found"
                ));

        if (order.getStatus() != OrderStatus.PLACED) {
            throw new OrderCannotBeCancelledException(
                    "Only placed orders can be cancelled"
            );
        }

        // 3. Collect unique book IDs and sort them.
        List<Long> bookIds = order.getItems()
                .stream()
                .map(item -> item.getBook().getId())
                .distinct()
                .sorted()
                .toList();

        // 4. Lock books in ascending ID order.
        List<Book> lockedBooks = lockBooksByIds(bookIds);

        Map<Long, Book> bookMap = lockedBooks.stream()
                .collect(Collectors.toMap(
                        Book::getId,
                        Function.identity()
                ));

        // 5. Restore stock for each order item.
        for (OrderItem item : order.getItems()) {

            Book book = bookMap.get(item.getBook().getId());

            if (book == null) {
                throw new BookNotFoundException(
                        "Book not found"
                );
            }

            book.setAvailableQuantity(
                    book.getAvailableQuantity() + item.getQuantity()
            );

            log.info(
                    "Stock restored for book ID: {}",
                    book.getId()
            );
        }

        // 6. Mark the order as cancelled.
        order.setStatus(OrderStatus.CANCELLED);

        log.info(
                "Order cancelled successfully. Order ID: {}",
                orderId
        );
    }

    private void validateCartNotEmpty(Cart cart) {

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
        }
    }

    private Cart getCart(User user) {

        return cartJpaRepository.findByUserId(user.getId())
                .orElseThrow(() -> new CartNotFoundException(
                        "Cart not found"
                ));
    }
}
