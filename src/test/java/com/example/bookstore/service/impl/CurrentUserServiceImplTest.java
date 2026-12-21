package com.example.bookstore.service.impl;

import com.example.bookstore.entity.User;
import com.example.bookstore.repo.UserJpaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CurrentUserServiceImplTest {

    @Mock
    private UserJpaRepository userJpaRepository;

    @InjectMocks
    private CurrentUserServiceImpl currentUserService;

    private User user;

    private final String email = "reader@example.com";
    private final String password = "password123";

    @BeforeEach
    void setUp() {
        user = mock(User.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getCurrentUserReturnsAuthenticatedUser() {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(email, password, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        when(userJpaRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        User result = currentUserService.getCurrentUser();

        assertSame(user, result);

        verify(userJpaRepository).findByEmail(email);
    }

    @Test
    void getCurrentUserThrowsExceptionWhenAuthenticationIsNull() {
        SecurityContextHolder.clearContext();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> currentUserService.getCurrentUser()
        );

        verifyNoInteractions(userJpaRepository);
    }

    @Test
    void getCurrentUserThrowsExceptionWhenUserIsNotAuthenticated() {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        email,
                        password
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        // UsernamePasswordAuthenticationToken with null authorities
        // is not authenticated.

        assertFalse(authentication.isAuthenticated());

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> currentUserService.getCurrentUser()
        );

        verifyNoInteractions(userJpaRepository);
    }

    @Test
    void getCurrentUserThrowsExceptionWhenUserDoesNotExist() {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(email, password, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        when(userJpaRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        UsernameNotFoundException exception = assertThrows(
                UsernameNotFoundException.class,
                () -> currentUserService.getCurrentUser()
        );

        assertEquals(
                "User not found with email: " + email,
                exception.getMessage()
        );

        verify(userJpaRepository).findByEmail(email);
    }
}