package com.example.bookstore.service.impl;

import com.example.bookstore.dto.auth.AuthResponse;
import com.example.bookstore.dto.auth.LoginRequest;
import com.example.bookstore.dto.auth.RegisterRequest;
import com.example.bookstore.dto.auth.UserResponse;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.User;
import com.example.bookstore.exception.EmailAlreadyExistsException;
import com.example.bookstore.mapper.UserMapper;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.repo.UserJpaRepository;
import com.example.bookstore.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserJpaRepository userJpaRepository;
    private final CartJpaRepository cartJpaRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuthenticationManager authenticationManager;

    @Override
    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userJpaRepository.existsByEmail(request.email())) {
            log.warn("Registration failed: Email already registered");
            throw new EmailAlreadyExistsException(
                    "Email is already registered: " + request.email()
            );
        }

        User user = userMapper.toEntity(request);
        user.setPassword(passwordEncoder.encode(request.password()));

        User savedUser = userJpaRepository.save(user);

        Cart cart = Cart.builder()
                .user(savedUser)
                .build();

        cartJpaRepository.save(cart);

        log.info("User registered successfully. UserId: {}", savedUser.getId());

        return userMapper.toResponse(savedUser);
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.email(),
                                request.password()
                        )
                );

        String email = authentication.getName();

        User user = userJpaRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "User not found"
                ));

        log.info("User logged in successfully. UserId: {}", user.getId());
        UserResponse userResponse = userMapper.toResponse(user);
        return userMapper.toAuthResponse(userResponse);
    }
}