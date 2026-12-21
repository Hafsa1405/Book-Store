package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.dto.order.OrderResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.entity.Order;
import com.example.bookstore.entity.OrderItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.OrderStatus;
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
import com.example.bookstore.service.OrderService;
import com.example.bookstore.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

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

    @Override
    @Transactional
    public OrderResponse checkout(CheckoutRequest request) {

        User user = currentUserService.getCurrentUser();
        log.info("Checkout initiated for userId: {}", user.getId());

        Cart cart = getCart(user);
        validateCartNotEmpty(cart);
        validateStockAvailability(cart);

        BigDecimal totalAmount = calculateTotalAmount(cart);

        processPayment(request, totalAmount);

        Order order = orderFactory.createOrder(user, request.paymentMethod(), totalAmount, cart);

        updateBookStock(cart);

        Order savedOrder = orderJpaRepository.save(order);
        log.info("Order created successfully. OrderId: {}, UserId: {}, ItemCount: {}",
                savedOrder.getId(),
                user.getId(),
                savedOrder.getItems().size());

        clearCart(cart);

        return orderMapper.toOrderResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrderHistory() {
        User user = currentUserService.getCurrentUser();

        List<Order> orders =
                orderJpaRepository.findByUserId(user.getId());

        log.info("Order history retrieved for userId: {}, OrderCount: {}",
                user.getId(), orders.size());
        return orders.stream()
                .map(orderMapper::toOrderResponse)
                .toList();
    }

    @Override
    @Transactional
    public void cancelOrder(Long orderId) {
        User user = currentUserService.getCurrentUser();
        log.info("Order cancellation initiated. OrderId: {}, UserId: {}",
                orderId, user.getId());

        Order order = orderJpaRepository
                .findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> {
                    log.warn("Order cancellation rejected. OrderId: {} not found for userId: {}",
                            orderId, user.getId());
                    return new OrderNotFoundException("Order not found");
                });

        if (order.getStatus() != OrderStatus.PLACED) {
            log.warn("Order cancellation rejected. OrderId: {}, Status: {}",
                    orderId, order.getStatus());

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

    private void validateStockAvailability(Cart cart) {
        for (CartItem cartItem : cart.getItems()) {

            Book book = cartItem.getBook();

            if (cartItem.getQuantity() > book.getAvailableQuantity()) {
                log.warn("Checkout rejected due to insufficient stock for bookId: {}",
                        book.getId());
                throw new OutOfStockException(
                        "Insufficient stock for book: "
                                + book.getTitle()
                                + ". Available stock: "
                                + book.getAvailableQuantity()
                );
            }
        }
    }

    private BigDecimal calculateTotalAmount(Cart cart) {
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Book book = cartItem.getBook();

            BigDecimal itemTotal = book.getPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()));

            totalAmount = totalAmount.add(itemTotal);
        }

        return totalAmount;
    }

    private void processPayment(
            CheckoutRequest request,
            BigDecimal totalAmount) {
        log.info("Payment processing initiated. Method: {}, Amount: {}",
                request.paymentMethod(), totalAmount);
        boolean paymentSuccessful = paymentService.processPayment(
                request.paymentMethod(),
                totalAmount
        );

        if (!paymentSuccessful) {
            log.warn("Payment processing failed. Method: {}",
                    request.paymentMethod());
            throw new PaymentFailedException("Payment failed");
        }
        log.info("Payment processing completed successfully. Method: {}, Amount: {}",
                request.paymentMethod(), totalAmount);
    }

    private void updateBookStock(Cart cart) {
        for (CartItem cartItem : cart.getItems()) {

            Book book = cartItem.getBook();

            book.setAvailableQuantity(
                    book.getAvailableQuantity() - cartItem.getQuantity()
            );

            bookJpaRepository.save(book);
        }
    }

    private void clearCart(Cart cart) {
        cart.getItems().clear();
        cartJpaRepository.save(cart);
        log.info("Cart cleared successfully for userId: {}", cart.getUser().getId());
    }

    private Cart getCart(User user) {
        return cartJpaRepository.findByUserId(user.getId())
                .orElseThrow(() ->
                        new CartNotFoundException("Cart not found"));
    }
}