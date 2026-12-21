package com.example.bookstore.mapper;

import com.example.bookstore.dto.auth.AuthResponse;
import com.example.bookstore.dto.auth.RegisterRequest;
import com.example.bookstore.dto.auth.UserResponse;
import com.example.bookstore.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);
    User toEntity(RegisterRequest request);
    // UserResponse -> AuthResponse
    @Mapping(target = "message", constant = "Login successful")
    @Mapping(source = "userResponse", target = "user")
    AuthResponse toAuthResponse(UserResponse userResponse);
}