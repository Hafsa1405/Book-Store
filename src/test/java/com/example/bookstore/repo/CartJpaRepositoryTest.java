package com.example.bookstore.repo;

import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CartJpaRepositoryTest {

    @Autowired
    private CartJpaRepository cartJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private EntityManager entityManager;

    private User user;
    private Cart cart;

    @BeforeEach
    void setUp() {

        user = userJpaRepository.save(User.builder()
                .name("Test User")
                .email("test@example.com")
                .password("password")
                .createdAt(LocalDateTime.now())
                .build());

        cart = Cart.builder()
                .user(user)
                .build();
    }

    @Test
    void shouldSaveCart() {

        Cart savedCart = cartJpaRepository.save(cart);

        assertThat(savedCart.getId()).isNotNull();
        assertThat(savedCart.getUser().getId()).isEqualTo(user.getId());
    }

    @Test
    void shouldFindCartByUserId() {

        Cart savedCart = cartJpaRepository.save(cart);

        Optional<Cart> result =
                cartJpaRepository.findByUserId(user.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedCart.getId());
        assertThat(result.get().getUser().getEmail())
                .isEqualTo("test@example.com");
    }

    @Test
    void shouldReturnEmptyWhenCartDoesNotExist() {

        Optional<Cart> result =
                cartJpaRepository.findByUserId(999L);

        assertThat(result).isEmpty();
    }

    @Test
    void shouldDeleteCart() {

        Cart savedCart = cartJpaRepository.save(cart);

        Long cartId = savedCart.getId();

        cartJpaRepository.delete(savedCart);
        entityManager.flush();
        entityManager.clear();

        Optional<Cart> result =
                cartJpaRepository.findById(cartId);

        assertThat(result).isEmpty();
    }
}