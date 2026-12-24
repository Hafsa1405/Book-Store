package com.example.bookstore.controller;

import com.example.bookstore.entity.Book;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.User;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.repo.BookJpaRepository;
import com.example.bookstore.repo.CartJpaRepository;
import com.example.bookstore.repo.UserJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CartControllerTest {

    private static final String EMAIL = "carttest@example.com";
    private static final String PASSWORD = "Password@123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private CartJpaRepository cartJpaRepository;

    private Long bookId;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {

        User user = User.builder()
                .name("Cart Test User")
                .email(EMAIL)
                .password(passwordEncoder.encode(PASSWORD))
                .build();

        User savedUser = userJpaRepository.save(user);

        Cart cart = Cart.builder()
                .user(savedUser)
                .build();

        cartJpaRepository.save(cart);

        Book book = Book.builder()
                .title("Clean Code")
                .author("Robert C. Martin")
                .genre(BookGenre.values()[0])
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .build();

        Book savedBook = bookJpaRepository.save(book);

        bookId = savedBook.getId();
    }

    // ---------------- GET CART ----------------

    @Test
    void shouldGetEmptyCart() throws Exception {

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartId").isNumber())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    // ---------------- ADD CART ITEM ----------------

    @Test
    void shouldAddItemToCart() throws Exception {

        String request = """
                {
                    "bookId": %d,
                    "quantity": 2
                }
                """.formatted(bookId);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].bookId").value(bookId))
                .andExpect(jsonPath("$.items[0].bookTitle")
                        .value("Clean Code"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(1000.00))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalAmount").value(1000.00));
    }

    @Test
    void shouldIncreaseExistingCartItemQuantityWhenSameBookIsAddedAgain()
            throws Exception {

        addBookToCart(2);

        String request = """
            {
                "bookId": %d,
                "quantity": 3
            }
            """.formatted(bookId);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].bookId").value(bookId))
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.items[0].subtotal").value(2500.00))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.totalAmount").value(2500.00));
    }

    @Test
    void shouldReturnBadRequestWhenBookIdIsMissing() throws Exception {

        String request = """
                {
                    "quantity": 2
                }
                """;

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldReturnBadRequestWhenQuantityIsZero() throws Exception {

        String request = """
                {
                    "bookId": %d,
                    "quantity": 0
                }
                """.formatted(bookId);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldReturnNotFoundWhenAddingNonExistingBook() throws Exception {

        String request = """
                {
                    "bookId": 99999,
                    "quantity": 1
                }
                """;

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturnConflictWhenRequestedQuantityExceedsStock()
            throws Exception {

        String request = """
                {
                    "bookId": %d,
                    "quantity": 11
                }
                """.formatted(bookId);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------------- UPDATE CART ITEM ----------------

    @Test
    void shouldUpdateCartItemQuantity() throws Exception {

        addBookToCart(2);

        String request = """
                {
                    "quantity": 5
                }
                """;

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId)
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.items[0].subtotal").value(2500.00))
                .andExpect(jsonPath("$.totalItems").value(5))
                .andExpect(jsonPath("$.totalAmount").value(2500.00));
    }

    @Test
    void shouldReturnBadRequestWhenUpdatingWithZeroQuantity()
            throws Exception {

        addBookToCart(2);

        String request = """
                {
                    "quantity": 0
                }
                """;

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId)
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingNonExistingCartItem()
            throws Exception {

        String request = """
                {
                    "quantity": 3
                }
                """;

        mockMvc.perform(put("/api/cart/items/{bookId}", 99999L)
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturnConflictWhenUpdatedQuantityExceedsStock()
            throws Exception {

        addBookToCart(2);

        String request = """
                {
                    "quantity": 11
                }
                """;

        mockMvc.perform(put("/api/cart/items/{bookId}", bookId)
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ---------------- REMOVE CART ITEM ----------------

    @Test
    void shouldRemoveItemFromCart() throws Exception {

        addBookToCart(2);

        mockMvc.perform(delete("/api/cart/items/{bookId}", bookId)
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    @Test
    void shouldReturnNotFoundWhenRemovingNonExistingCartItem()
            throws Exception {

        mockMvc.perform(delete("/api/cart/items/{bookId}", 99999L)
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------------- SECURITY TESTS ----------------

    @Test
    void shouldReturnUnauthorizedWhenUserIsNotAuthenticated()
            throws Exception {

        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnUnauthorizedWhenCredentialsAreInvalid()
            throws Exception {

        mockMvc.perform(get("/api/cart")
                        .with(httpBasic(EMAIL, "WrongPassword")))
                .andExpect(status().isUnauthorized());
    }


    @Test
    void shouldReturnOnlyAuthenticatedUsersOwnCart() throws Exception {

        // Add an item to the first user's cart.
        addBookToCart(2);

        // Create a second user.
        String secondEmail = "secondcartuser@example.com";
        String secondPassword = "Password@123";

        User secondUser = User.builder()
                .name("Second Cart User")
                .email(secondEmail)
                .password(passwordEncoder.encode(secondPassword))
                .build();

        User savedSecondUser = userJpaRepository.save(secondUser);

        Cart secondCart = Cart.builder()
                .user(savedSecondUser)
                .build();

        cartJpaRepository.save(secondCart);

        // Authenticate as the second user.
        mockMvc.perform(get("/api/cart")
                        .with(httpBasic(secondEmail, secondPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartId").value(secondCart.getId()))
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));
    }

    // ---------------- HELPER METHOD ----------------

    private void addBookToCart(Integer quantity) throws Exception {

        String request = """
                {
                    "bookId": %d,
                    "quantity": %d
                }
                """.formatted(bookId, quantity);

        mockMvc.perform(post("/api/cart/items")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());
    }
}