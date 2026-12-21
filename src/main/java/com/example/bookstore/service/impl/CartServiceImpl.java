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
import com.example.bookstore.service.CartService;
import com.example.bookstore.service.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class CartServiceImpl implements CartService {

    private final CartJpaRepository cartJpaRepository;
    private final CartItemJpaRepository cartItemJpaRepository;
    private final BookJpaRepository bookJpaRepository;
    private final CurrentUserService currentUserService;
    private final CartMapper cartMapper;

    @Override
    public CartResponse getCart() {
        Cart cart = getOrCreateCart();
        return cartMapper.toCartResponse(cart);
    }

    @Override
    public CartResponse addItem(AddCartItemRequest request) {
        Cart cart = getOrCreateCart();
        Book book = bookJpaRepository.findById(request.bookId())
                .orElseThrow(() -> {
                    log.warn("Cannot add item: Book not found. BookId: {}",
                            request.bookId());
                    return new BookNotFoundException(
                            "Book not found with id: " + request.bookId()
                    );
                });
        CartItem cartItem = cartItemJpaRepository
                .findByCartIdAndBookId(cart.getId(), book.getId())
                .orElse(null);

        int newQuantity;
        if (cartItem != null) {
            newQuantity =
                    cartItem.getQuantity() + request.quantity();
            checkStockAvailability(book, newQuantity);

            cartItem.setQuantity(newQuantity);

        } else {
            newQuantity = request.quantity();
            checkStockAvailability(book, newQuantity);

            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .book(book)
                    .quantity(newQuantity)
                    .build();

            cart.addItem(newItem);
        }

        cartJpaRepository.save(cart);
        log.info("Item added to cart. UserId: {}, BookId: {}, Quantity: {}",
                cart.getUser().getId(), book.getId(), newQuantity);
        return cartMapper.toCartResponse(cart);
    }

    @Override
    public CartResponse updateItem(
            Long bookId,
            UpdateCartItemRequest request) {
        Cart cart = getCartByUser();
        CartItem cartItem = getCartItemByBookId(cart, bookId);

        checkStockAvailability(cartItem.getBook(), request.quantity());
        
        cartItem.setQuantity(request.quantity());
        cartJpaRepository.save(cart);
        log.info("Cart item quantity updated. UserId: {}, BookId: {}, Quantity: {}",
                cart.getUser().getId(), bookId, request.quantity());
        return cartMapper.toCartResponse(cart);
    }

    @Override
    public CartResponse removeItem(Long bookId) {
        Cart cart = getCartByUser();
        CartItem cartItem = getCartItemByBookId(cart, bookId);

        cart.removeItem(cartItem);
        cartItemJpaRepository.delete(cartItem);
        log.info("Item removed from cart. UserId: {}, BookId: {}",
                cart.getUser().getId(), bookId);
        return cartMapper.toCartResponse(cart);
    }

    private Cart getOrCreateCart() {
        User user = currentUserService.getCurrentUser();

        return cartJpaRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    Cart cart = Cart.builder()
                            .user(user)
                            .build();

                    Cart savedCart = cartJpaRepository.save(cart);

                    log.info("Cart created for user. UserId: {}", user.getId());

                    return savedCart;
                });
    }

    private Cart getCartByUser() {
        User user = currentUserService.getCurrentUser();
        return cartJpaRepository.findByUserId(user.getId())
                .orElseThrow(() ->{
                    log.warn("Cart not found for user. UserId: {}", user.getId());
                    return new CartNotFoundException(
                            "Your cart is empty. Please add items to your cart."
                    );
                });
    }

    private CartItem getCartItemByBookId(Cart cart, Long bookId) {
        return cartItemJpaRepository
                .findByCartIdAndBookId(cart.getId(), bookId)
                .orElseThrow(() -> {
                    log.warn("Cart item not found. CartId: {}, BookId: {}",
                            cart.getId(), bookId);
                    return new CartItemNotFoundException(
                            "Book with id " + bookId + " not found in your cart."
                    );
                });
    }

    private void checkStockAvailability(Book book, int requestedQuantity) {
        if (requestedQuantity > book.getAvailableQuantity()) {
            log.warn("Insufficient stock. BookId: {}, RequestedQuantity: {}, AvailableQuantity: {}",
                    book.getId(), requestedQuantity, book.getAvailableQuantity());
            throw new OutOfStockException("Requested quantity for book '" + book.getTitle() + "' exceeds available stock.");
        }
    }
}