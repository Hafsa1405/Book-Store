
package com.example.bookstore.service.impl;

import com.example.bookstore.dto.auth.AuthResponse;
import com.example.bookstore.dto.auth.LoginRequest;
import com.example.bookstore.dto.auth.RegisterRequest;
import com.example.bookstore.dto.auth.UserResponse;
import com.example.bookstore.entity.User;
import com.example.bookstore.exception.EmailAlreadyExistsException;
import com.example.bookstore.mapper.UserMapper;
import com.example.bookstore.repo.UserJpaRepository;
import com.example.bookstore.service.CartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final String EMAIL = "reader@example.com";
    private static final String PASSWORD = "password123";
    private static final String ENCODED_PASSWORD = "encoded-password";

    @Mock
    private UserJpaRepository userJpaRepository;

    @Mock
    private CartService cartService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AuthenticationManager authenticationManager;

    private AuthServiceImpl service;
    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        service = new AuthServiceImpl(
                userJpaRepository,
                passwordEncoder,
                userMapper,
                authenticationManager,
                cartService
        );

        registerRequest = new RegisterRequest(
                "Reader",
                EMAIL,
                PASSWORD
        );

        loginRequest = new LoginRequest(EMAIL, PASSWORD);
    }

    // ---------------- REGISTRATION TESTS ----------------

    @Test
    void registerEncodesPasswordCreatesCartAndReturnsMappedSavedUser() {

        User user = User.builder()
                .name("Reader")
                .email(EMAIL)
                .password(PASSWORD)
                .build();

        User savedUser = User.builder()
                .id(1L)
                .name("Reader")
                .email(EMAIL)
                .password(ENCODED_PASSWORD)
                .build();

        UserResponse response =
                new UserResponse(1L, "Reader", EMAIL);

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenReturn(user);
        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        when(userJpaRepository.save(user)).thenAnswer(invocation -> {
            assertEquals(ENCODED_PASSWORD, user.getPassword());
            return savedUser;
        });

        when(userMapper.toResponse(savedUser)).thenReturn(response);

        assertSame(response, service.register(registerRequest));

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        InOrder inOrder = inOrder(
                userJpaRepository,
                userMapper,
                passwordEncoder,
                cartService
        );

        inOrder.verify(userJpaRepository).existsByEmail(EMAIL);
        inOrder.verify(userMapper).toEntity(registerRequest);
        inOrder.verify(passwordEncoder).encode(PASSWORD);
        inOrder.verify(userJpaRepository).save(user);

        inOrder.verify(cartService)
                .createCartForUser(userCaptor.capture());

        inOrder.verify(userMapper).toResponse(savedUser);

        assertSame(savedUser, userCaptor.getValue());

        verifyNoMoreInteractions(
                userJpaRepository,
                cartService,
                userMapper,
                passwordEncoder
        );

        verifyNoInteractions(authenticationManager);
    }

    @Test
    void registerRejectsExistingEmailBeforeMappingOrEncoding() {

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(true);

        EmailAlreadyExistsException exception = assertThrows(
                EmailAlreadyExistsException.class,
                () -> service.register(registerRequest)
        );

        assertEquals(
                "Email is already registered: " + EMAIL,
                exception.getMessage()
        );

        verify(userJpaRepository).existsByEmail(EMAIL);
        verifyNoMoreInteractions(userJpaRepository);

        verifyNoInteractions(
                cartService,
                passwordEncoder,
                userMapper,
                authenticationManager
        );
    }

    @Test
    void registerPropagatesEmailLookupFailure() {

        RuntimeException failure =
                new IllegalStateException("database unavailable");

        when(userJpaRepository.existsByEmail(EMAIL))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        verify(userJpaRepository).existsByEmail(EMAIL);
        verifyNoMoreInteractions(userJpaRepository);

        verifyNoInteractions(
                cartService,
                passwordEncoder,
                userMapper,
                authenticationManager
        );
    }

    @Test
    void registerPropagatesEntityMappingFailureWithoutSaving() {

        RuntimeException failure =
                new IllegalStateException("mapping failed");

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        verify(userJpaRepository, never()).save(any());
        verify(userMapper, never()).toResponse(any());

        verifyNoInteractions(
                cartService,
                passwordEncoder,
                authenticationManager
        );
    }

    @Test
    void registerPropagatesEncodingFailureWithoutSaving() {

        User user = User.builder()
                .email(EMAIL)
                .build();

        RuntimeException failure =
                new IllegalStateException("encoder failed");

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenReturn(user);
        when(passwordEncoder.encode(PASSWORD)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        verify(userJpaRepository, never()).save(any());
        verify(userMapper, never()).toResponse(any());

        verifyNoInteractions(
                cartService,
                authenticationManager
        );
    }

    @Test
    void registerPropagatesSaveFailureWithoutCreatingCart() {

        User user = User.builder()
                .email(EMAIL)
                .build();

        RuntimeException failure =
                new IllegalStateException("save failed");

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenReturn(user);
        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(ENCODED_PASSWORD);
        when(userJpaRepository.save(user)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        assertEquals(ENCODED_PASSWORD, user.getPassword());

        verify(userJpaRepository).save(user);
        verify(userMapper, never()).toResponse(any());

        verifyNoInteractions(
                cartService,
                authenticationManager
        );
    }

    @Test
    void registerPropagatesCartCreationFailureWithoutMappingResponse() {

        User user = User.builder()
                .email(EMAIL)
                .build();

        User savedUser = User.builder()
                .id(1L)
                .email(EMAIL)
                .build();

        RuntimeException failure =
                new IllegalStateException("cart creation failed");

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenReturn(user);
        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(ENCODED_PASSWORD);
        when(userJpaRepository.save(user)).thenReturn(savedUser);

        doThrow(failure)
                .when(cartService)
                .createCartForUser(savedUser);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        InOrder inOrder = inOrder(
                userJpaRepository,
                cartService
        );

        inOrder.verify(userJpaRepository).save(user);
        inOrder.verify(cartService).createCartForUser(savedUser);

        verify(userMapper, never()).toResponse(any());

        verifyNoInteractions(authenticationManager);
    }

    @Test
    void registerPropagatesResponseMappingFailureAfterCartCreation() {

        User user = User.builder()
                .email(EMAIL)
                .build();

        User savedUser = User.builder()
                .id(1L)
                .email(EMAIL)
                .build();

        RuntimeException failure =
                new IllegalStateException("response mapping failed");

        when(userJpaRepository.existsByEmail(EMAIL)).thenReturn(false);
        when(userMapper.toEntity(registerRequest)).thenReturn(user);
        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(ENCODED_PASSWORD);
        when(userJpaRepository.save(user)).thenReturn(savedUser);

        when(userMapper.toResponse(savedUser)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.register(registerRequest)
                )
        );

        InOrder inOrder = inOrder(
                userJpaRepository,
                cartService,
                userMapper
        );

        inOrder.verify(userJpaRepository).save(user);
        inOrder.verify(cartService).createCartForUser(savedUser);
        inOrder.verify(userMapper).toResponse(savedUser);

        verifyNoInteractions(authenticationManager);
    }

    // ---------------- LOGIN TESTS ----------------

    @Test
    void loginReturnsMappedAuthenticationResponseForValidCredentials() {

        User user = User.builder()
                .id(1L)
                .email(EMAIL)
                .password(ENCODED_PASSWORD)
                .build();

        UserResponse userResponse =
                new UserResponse(1L, "Reader", EMAIL);

        AuthResponse response =
                new AuthResponse(userResponse, "Login successful");

        Authentication authenticated =
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenReturn(authenticated);

        when(userJpaRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(userMapper.toResponse(user)).thenReturn(userResponse);
        when(userMapper.toAuthResponse(userResponse)).thenReturn(response);

        assertSame(response, service.login(loginRequest));

        ArgumentCaptor<UsernamePasswordAuthenticationToken> tokenCaptor =
                ArgumentCaptor.forClass(
                        UsernamePasswordAuthenticationToken.class
                );

        InOrder inOrder =
                inOrder(authenticationManager, userJpaRepository, userMapper);

        inOrder.verify(authenticationManager)
                .authenticate(tokenCaptor.capture());

        inOrder.verify(userJpaRepository).findByEmail(EMAIL);
        inOrder.verify(userMapper).toResponse(user);
        inOrder.verify(userMapper).toAuthResponse(userResponse);

        UsernamePasswordAuthenticationToken token =
                tokenCaptor.getValue();

        assertEquals(EMAIL, token.getPrincipal());
        assertEquals(PASSWORD, token.getCredentials());
        assertFalse(token.isAuthenticated());

        assertTrue(authenticated.isAuthenticated());

        verifyNoMoreInteractions(
                authenticationManager,
                userJpaRepository,
                userMapper
        );

        verifyNoInteractions(passwordEncoder, cartService);
    }

    @Test
    void loginPropagatesBadCredentialsExceptionWhenAuthenticationFails() {

        BadCredentialsException failure =
                new BadCredentialsException("Invalid email or password");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        BadCredentialsException.class,
                        () -> service.login(loginRequest)
                )
        );

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );

        verifyNoInteractions(
                userJpaRepository,
                userMapper,
                passwordEncoder,
                cartService
        );
    }

    @Test
    void loginThrowsExceptionWhenAuthenticatedUserIsNotFoundInRepository() {

        Authentication authenticated =
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenReturn(authenticated);

        when(userJpaRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.login(loginRequest)
        );

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );

        verify(userJpaRepository).findByEmail(EMAIL);

        verifyNoInteractions(
                userMapper,
                passwordEncoder,
                cartService
        );
    }

    @Test
    void loginPropagatesRepositoryLookupFailureWithoutMappingUser() {

        Authentication authenticated =
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        RuntimeException failure =
                new IllegalStateException("database unavailable");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenReturn(authenticated);

        when(userJpaRepository.findByEmail(EMAIL)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.login(loginRequest)
                )
        );

        verifyNoInteractions(
                userMapper,
                passwordEncoder,
                cartService
        );
    }

    @Test
    void loginPropagatesUserMappingFailureWithoutCreatingAuthResponse() {

        User user = User.builder()
                .email(EMAIL)
                .password(ENCODED_PASSWORD)
                .build();

        Authentication authenticated =
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        RuntimeException failure =
                new IllegalStateException("user mapping failed");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenReturn(authenticated);

        when(userJpaRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(userMapper.toResponse(user)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.login(loginRequest)
                )
        );

        verify(userMapper, never()).toAuthResponse(any());

        verifyNoInteractions(passwordEncoder, cartService);
    }

    @Test
    void loginPropagatesAuthResponseMappingFailure() {

        User user = User.builder()
                .email(EMAIL)
                .password(ENCODED_PASSWORD)
                .build();

        UserResponse userResponse =
                new UserResponse(1L, "Reader", EMAIL);

        Authentication authenticated =
                new UsernamePasswordAuthenticationToken(
                        EMAIL,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                );

        RuntimeException failure =
                new IllegalStateException("auth mapping failed");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        )).thenReturn(authenticated);

        when(userJpaRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        when(userMapper.toResponse(user)).thenReturn(userResponse);
        when(userMapper.toAuthResponse(userResponse)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.login(loginRequest)
                )
        );

        verify(userJpaRepository, never()).save(any());

        verifyNoInteractions(passwordEncoder, cartService);
    }
}