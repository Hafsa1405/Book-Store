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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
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

    @Override
    @Transactional
    public OrderResponse checkout(
            String idempotencyKey,
            CheckoutRequest request) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key header cannot be empty"
            );
        }

        User user = currentUserService.getCurrentUser();

        log.info("Checkout initiated for userId: {}", user.getId());

        Cart cart = getCart(user);

        // Check whether this key has already been used.
        // This must happen before checking whether the cart is empty,
        // because a successful checkout clears the cart.
        IdempotencyRecord existingRecord =
                idempotencyRecordService.findRecord(user, idempotencyKey);

        if (existingRecord != null) {
            return handleDuplicateRequest(
                    request,
                    cart,
                    existingRecord
            );
        }

        validateCartNotEmpty(cart);

        // Generate a fingerprint for the checkout request.
        String requestHash = requestHashService.generateHash(request, cart);

        Long recordId;

        try {
            // Reserve the key before processing payment.
            recordId = idempotencyRecordService.reserveKey(
                    user,
                    idempotencyKey,
                    requestHash
            );

        } catch (DataIntegrityViolationException exception) {

            // Another concurrent request may have reserved this key.
            IdempotencyRecord duplicate =
                    idempotencyRecordService.findRecord(user, idempotencyKey);

            if (duplicate == null) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Checkout request could not be processed. Please retry."
                );
            }

            return handleDuplicateRequest(
                    request,
                    cart,
                    duplicate
            );
        }

        try {

            List<Book> lockedBooks = lockBooksForCheckout(cart);
            validateStockAvailability(cart, lockedBooks);

            BigDecimal totalAmount = calculateTotalAmount(cart, lockedBooks);

            processPayment(request, totalAmount, idempotencyKey);

            Order order = orderFactory.createOrder(
                    user,
                    request.paymentMethod(),
                    totalAmount,
                    cart
            );

            updateBookStock(cart, lockedBooks);

            Order savedOrder = orderJpaRepository.save(order);

            log.info(
                    "Order created successfully. OrderId: {}, UserId: {}, ItemCount: {}",
                    savedOrder.getId(),
                    user.getId(),
                    savedOrder.getItems().size()
            );

            clearCart(cart);

            idempotencyRecordService.markCompleted(recordId, savedOrder);

            return orderMapper.toOrderResponse(savedOrder);

        } catch (RuntimeException exception) {

            // Record the failed attempt in a separate transaction.
            idempotencyRecordService.markFailed(recordId);

            throw exception;
        }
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
                    "Completed checkout has no associated order"
            );
        }

        Order existingOrder = orderJpaRepository
                .findById(existingRecord.getOrder().getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Order associated with idempotency record was not found"
                ));

        // The same key cannot be reused with a different payment method.
        if (existingOrder.getPaymentMethod() != request.paymentMethod()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key has already been used for a different request"
            );
        }

        /*
         * If the cart is empty, it may be because the original successful
         * checkout cleared it. Return the original order.
         *
         * If the cart contains items, compare them with the original
         * checkout fingerprint to detect a different checkout request.
         */
        if (!cart.getItems().isEmpty()) {

            String currentRequestHash =
                    requestHashService.generateHash(request, cart);

            if (!existingRecord.getRequestHash().equals(currentRequestHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key has already been used for a different request"
                );
            }
        }

        log.info(
                "Returning existing order for duplicate checkout. OrderId: {}",
                existingOrder.getId()
        );

        return orderMapper.toOrderResponse(existingOrder);
    }


    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrderHistory(Pageable pageable) {

        User user = currentUserService.getCurrentUser();

        Page<OrderResponse> orders = orderJpaRepository
                .findByUserId(user.getId(), pageable)
                .map(orderMapper::toOrderResponse);

        log.info(
                "Order history retrieved for userId: {}, Page: {}, Size: {}, TotalOrders: {}",
                user.getId(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                orders.getTotalElements()
        );

        return orders;
    }


    @Override
    @Transactional
    public void cancelOrder(Long orderId) {

        User user = currentUserService.getCurrentUser();

        log.info(
                "Order cancellation initiated. OrderId: {}, UserId: {}",
                orderId,
                user.getId()
        );

        Order order = orderJpaRepository
                .findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> {
                    log.warn(
                            "Order cancellation rejected. OrderId: {} not found for userId: {}",
                            orderId,
                            user.getId()
                    );

                    return new OrderNotFoundException("Order not found");
                });

        if (order.getStatus() != OrderStatus.PLACED) {

            log.warn(
                    "Order cancellation rejected. OrderId: {}, Status: {}",
                    orderId,
                    order.getStatus()
            );

            throw new OrderCannotBeCancelledException(
                    "Order cannot be cancelled. Current status: "
                            + order.getStatus()
            );
        }

        for (OrderItem orderItem : order.getItems()) {

            Book book = orderItem.getBook();

            book.setAvailableQuantity(
                    book.getAvailableQuantity() + orderItem.getQuantity()
            );

            bookJpaRepository.save(book);
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderJpaRepository.save(order);

        log.info("Order cancelled successfully. OrderId: {}", orderId);
    }

    private void validateCartNotEmpty(Cart cart) {

        if (cart.getItems().isEmpty()) {
            log.warn("Checkout rejected because the cart is empty");

            throw new EmptyCartException(
                    "Cannot checkout with an empty cart"
            );
        }
    }


    private List<Book> lockBooksForCheckout(Cart cart) {
        List<Long> bookIds = cart.getItems()
                .stream()
                .map(item -> item.getBook().getId())
                .distinct()
                .sorted()
                .toList();

        List<Book> lockedBooks = new ArrayList<>();

        for (Long bookId : bookIds) {

            bookJpaRepository.findByIdForUpdate(bookId)
                    .ifPresent(lockedBooks::add);
        }

        return lockedBooks;
    }

    private void validateStockAvailability(
            Cart cart,
            List<Book> lockedBooks) {

        Map<Long, Book> booksById = lockedBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        for (CartItem cartItem : cart.getItems()) {

            Book book = booksById.get(cartItem.getBook().getId());

            if (book == null) {
                log.warn("Checkout rejected due to book ot found for bookId: {}",
                        cartItem.getBook().getId());
                throw new BookNotFoundException(
                        "Book not found: " + cartItem.getBook().getId()
                );
            }

            if (cartItem.getQuantity() > book.getAvailableQuantity()) {

                log.warn(
                        "Checkout rejected due to insufficient stock for bookId: {}",
                        book.getId()
                );

                throw new OutOfStockException(
                        "Insufficient stock for book: "
                                + book.getTitle()
                                + ". Available stock: "
                                + book.getAvailableQuantity()
                );
            }
        }
    }

    private BigDecimal calculateTotalAmount(
            Cart cart,
            List<Book> lockedBooks) {

        Map<Long, Book> booksById = lockedBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {

            Book book = booksById.get(cartItem.getBook().getId());

            BigDecimal itemTotal = book.getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            totalAmount = totalAmount.add(itemTotal);
        }

        return totalAmount;
    }

    private void processPayment(
            CheckoutRequest request,
            BigDecimal totalAmount,
            String idempotencyKey) {

        log.info(
                "Payment processing initiated. Method: {}, Amount: {}",
                request.paymentMethod(),
                totalAmount
        );

        boolean paymentSuccessful = paymentService.processPayment(
                request.paymentMethod(),
                totalAmount,
                idempotencyKey
        );

        if (!paymentSuccessful) {

            log.warn(
                    "Payment processing failed. Method: {}",
                    request.paymentMethod()
            );

            throw new PaymentFailedException("Payment failed");
        }

        log.info(
                "Payment processing completed successfully. Method: {}, Amount: {}",
                request.paymentMethod(),
                totalAmount
        );
    }

    private void updateBookStock(
            Cart cart,
            List<Book> lockedBooks) {

        Map<Long, Book> booksById = lockedBooks.stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        for (CartItem cartItem : cart.getItems()) {

            Book book = booksById.get(cartItem.getBook().getId());

            book.setAvailableQuantity(
                    book.getAvailableQuantity() - cartItem.getQuantity()
            );

            log.info(
                    "Stock updated for bookId: {}. Remaining quantity: {}",
                    book.getId(),
                    book.getAvailableQuantity()
            );
        }
    }

    private void clearCart(Cart cart) {

        cart.getItems().clear();
        cartJpaRepository.save(cart);

        log.info(
                "Cart cleared successfully for userId: {}",
                cart.getUser().getId()
        );
    }

    private Cart getCart(User user) {

        return cartJpaRepository.findByUserId(user.getId())
                .orElseThrow(() ->
                        new CartNotFoundException("Cart not found"));
    }
}