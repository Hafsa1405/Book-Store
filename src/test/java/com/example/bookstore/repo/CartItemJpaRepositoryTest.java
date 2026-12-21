package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.BookGenre;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CartItemJpaRepositoryTest {

    @Autowired
    private CartItemJpaRepository cartItemJpaRepository;

    @Autowired
    private CartJpaRepository cartJpaRepository;

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private EntityManager entityManager;

    private CartItem cartItem;

    @BeforeEach
    void setUp() {

        User user = userJpaRepository.save(User.builder()
                .name("Test User")
                .email("test@example.com")
                .password("password")
                .createdAt(LocalDateTime.now())
                .build());

        Book book = bookJpaRepository.save(Book.builder()
                .title("Clean Code")
                .author("Robert C. Martin")
                .genre(BookGenre.values()[0])
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .build());

        Cart cart = cartJpaRepository.save(Cart.builder()
                .user(user)
                .build());

        cartItem = cartItemJpaRepository.save(CartItem.builder()
                .cart(cart)
                .book(book)
                .quantity(2)
                .build());
    }

    @Test
    void shouldFindCartItemByCartIdAndBookId() {

        Optional<CartItem> result =
                cartItemJpaRepository.findByCartIdAndBookId(
                        cartItem.getCart().getId(),
                        cartItem.getBook().getId()
                );

        assertThat(result).isPresent();
        assertThat(result.get().getQuantity()).isEqualTo(2);
        assertThat(result.get().getBook().getTitle())
                .isEqualTo("Clean Code");
    }

    @Test
    void shouldReturnEmptyWhenCartItemDoesNotExist() {

        Optional<CartItem> result =
                cartItemJpaRepository.findByCartIdAndBookId(
                        cartItem.getCart().getId(),
                        999L
                );

        assertThat(result).isEmpty();
    }

    @Test
    void shouldDeleteCartItem() {

        Long cartItemId = cartItem.getId();

        cartItemJpaRepository.delete(cartItem);
        entityManager.flush();
        entityManager.clear();

        Optional<CartItem> result =
                cartItemJpaRepository.findById(cartItemId);

        assertThat(result).isEmpty();
    }
}