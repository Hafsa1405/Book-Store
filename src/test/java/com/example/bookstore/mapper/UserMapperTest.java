package com.example.bookstore.mapper;

import com.example.bookstore.dto.auth.AuthResponse;
import com.example.bookstore.dto.auth.RegisterRequest;
import com.example.bookstore.dto.auth.UserResponse;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.Role;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.*;

class UserMapperTest {
    private final UserMapper mapper = Mappers.getMapper(UserMapper.class);

    @Test
    void mapsUserToResponseWithoutPassword() {
        User user = User.builder().id(7L).name("Reader").email("reader@example.com")
                .password("secret").build();
        assertEquals(new UserResponse(7L, "Reader", "reader@example.com"), mapper.toResponse(user));
    }

    @Test
    void mapsRegistrationToEntityWithDefaultRole() {
        RegisterRequest request = new RegisterRequest("Reader", "reader@example.com", "password");
        User user = mapper.toEntity(request);

        assertEquals(request.name(), user.getName());
        assertEquals(request.email(), user.getEmail());
        assertEquals(request.password(), user.getPassword());
        assertNull(user.getId());
        assertNull(user.getCreatedAt());
        assertEquals(Role.USER, user.getRole());
    }

    @Test
    void mapsUserResponseToAuthenticationResponse() {
        UserResponse user = new UserResponse(7L, "Reader", "reader@example.com");
        AuthResponse result = mapper.toAuthResponse(user);
        assertSame(user, result.user());
        assertEquals("Login successful", result.message());
    }

    @Test
    void handlesNullSourcesAndNullableFields() {
        assertNull(mapper.toResponse(null));
        assertNull(mapper.toEntity(null));
        assertNull(mapper.toAuthResponse(null));
        assertEquals(new UserResponse(null, null, null), mapper.toResponse(User.builder().build()));
        User user = mapper.toEntity(new RegisterRequest(null, null, null));
        assertNull(user.getName());
        assertNull(user.getEmail());
        assertNull(user.getPassword());
        assertEquals(Role.USER, user.getRole());
        UserResponse emptyResponse = new UserResponse(null, null, null);
        assertEquals(new AuthResponse(emptyResponse, "Login successful"), mapper.toAuthResponse(emptyResponse));
    }
}