package com.example.bookstore.repo;

import com.example.bookstore.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class UserJpaRepositoryTest {

    @Autowired
    private UserJpaRepository userJpaRepository;

    private final String email = "test@example.com";

    private User createUser(String email) {
        return User.builder()
                .name("Test User")
                .email(email)
                .password("password")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void shouldSaveUser() {

        User user = createUser(email);

        User savedUser = userJpaRepository.save(user);

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getName()).isEqualTo("Test User");
        assertThat(savedUser.getEmail()).isEqualTo(email);
    }

    @Test
    void shouldFindUserByEmail() {

        User savedUser = userJpaRepository.save(
                createUser(email)
        );

        Optional<User> result = userJpaRepository.findByEmail(
                email
        );

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedUser.getId());
        assertThat(result.get().getEmail()).isEqualTo(email);
    }

    @Test
    void shouldReturnEmptyWhenEmailDoesNotExist() {

        Optional<User> result = userJpaRepository.findByEmail(
                "unknown@example.com"
        );

        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnTrueWhenEmailExists() {

        userJpaRepository.save(createUser(email));

        boolean exists = userJpaRepository.existsByEmail(
                email
        );

        assertThat(exists).isTrue();
    }

    @Test
    void shouldReturnFalseWhenEmailDoesNotExist() {

        boolean exists = userJpaRepository.existsByEmail(
                "unknown@example.com"
        );

        assertThat(exists).isFalse();
    }
}