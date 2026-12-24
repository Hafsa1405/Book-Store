package com.example.bookstore.controller;

import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.User;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.repo.UserJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private CartJpaRepository cartJpaRepository;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    @Test
    void shouldRegisterUserSuccessfully() throws Exception {

        String request = """
                {
                    "name": "Test User",
                    "email": "register@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Test User"))
                .andExpect(jsonPath("$.email")
                        .value("register@example.com"));

        User savedUser = userJpaRepository
                .findByEmail("register@example.com")
                .orElseThrow();

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getPassword())
                .isNotEqualTo("Password@123");

        assertThat(passwordEncoder.matches(
                "Password@123",
                savedUser.getPassword()
        )).isTrue();
    }

    @Test
    void shouldReturnConflictWhenEmailAlreadyExists() throws Exception {

        String request = """
                {
                    "name": "Test User",
                    "email": "duplicate@example.com",
                    "password": "Password@123"
                }
                """;

        // First registration
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        // Second registration with the same email
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnBadRequestWhenNameIsBlank() throws Exception {

        String request = """
                {
                    "name": "",
                    "email": "invalid@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("name: Name is required"));
    }

    @Test
    void shouldReturnBadRequestWhenEmailIsInvalid() throws Exception {

        String request = """
                {
                    "name": "Test User",
                    "email": "invalid-email",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("email: Please provide a valid email"));
    }

    @Test
    void shouldReturnBadRequestWhenPasswordIsTooShort() throws Exception {

        String request = """
                {
                    "name": "Test User",
                    "email": "short@example.com",
                    "password": "123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("password: Password must contain at least 8 characters"));
    }

    @Test
    void shouldReturnBadRequestWhenRegistrationFieldsAreMissing()
            throws Exception {

        String request = """
                {
                    "name": "",
                    "email": "",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }


    @Test
    void shouldCreateCartWhenUserRegistersSuccessfully() throws Exception {
        String email = "cart-registration@example.com";

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "name": "Cart User",
                                "email": "cart-registration@example.com",
                                "password": "password123"
                            }
                            """))
                .andExpect(status().isCreated());

        User savedUser = userJpaRepository.findByEmail(email)
                .orElseThrow();

        Cart savedCart = cartJpaRepository.findByUserId(savedUser.getId())
                .orElseThrow();

        assertThat(savedCart).isNotNull();
        assertThat(savedCart.getUser().getId()).isEqualTo(savedUser.getId());
    }

    // ---------------- LOGIN TESTS ----------------

    @Test
    void shouldLoginSuccessfully() throws Exception {

        // Register user first
        String registerRequest = """
                {
                    "name": "Login User",
                    "email": "login@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerRequest))
                .andExpect(status().isCreated());

        // Login using registered credentials
        String loginRequest = """
                {
                    "email": "login@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").isNumber())
                .andExpect(jsonPath("$.user.name").value("Login User"))
                .andExpect(jsonPath("$.user.email")
                        .value("login@example.com"))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnUnauthorizedWhenPasswordIsIncorrect()
            throws Exception {

        String registerRequest = """
                {
                    "name": "Login User",
                    "email": "wrongpassword@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerRequest))
                .andExpect(status().isCreated());

        String loginRequest = """
                {
                    "email": "wrongpassword@example.com",
                    "password": "WrongPassword@123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void shouldReturnUnauthorizedWhenUserDoesNotExist()
            throws Exception {

        String loginRequest = """
                {
                    "email": "unknown@example.com",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldReturnBadRequestWhenLoginEmailIsInvalid()
            throws Exception {

        String loginRequest = """
                {
                    "email": "invalid-email",
                    "password": "Password@123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldReturnBadRequestWhenLoginPasswordIsMissing()
            throws Exception {

        String loginRequest = """
                {
                    "email": "login@example.com",
                    "password": ""
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
