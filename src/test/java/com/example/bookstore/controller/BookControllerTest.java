
package com.example.bookstore.controller;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.repo.BookJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BookJpaRepository bookJpaRepository;

    // ---------------- GET ALL BOOKS ----------------

    @Test
    void shouldGetAllBooks() throws Exception {

        Book book = createBook("Clean Code", BookGenre.values()[0]);
        bookJpaRepository.save(book);

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].title")
                        .value("Clean Code"))
                .andExpect(jsonPath("$.content[0].author")
                        .value("Robert C. Martin"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true))
                .andExpect(jsonPath("$.empty").value(false));
    }

    @Test
    void shouldReturnEmptyPageWhenNoBooksExist() throws Exception {

        mockMvc.perform(get("/api/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.empty").value(true));
    }

    // ---------------- PAGINATION ----------------

    @Test
    void shouldReturnBooksBasedOnPageAndSize() throws Exception {

        bookJpaRepository.save(createBook("Book A", BookGenre.values()[0]));
        bookJpaRepository.save(createBook("Book B", BookGenre.values()[0]));
        bookJpaRepository.save(createBook("Book C", BookGenre.values()[0]));

        mockMvc.perform(get("/api/books")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));
    }

    @Test
    void shouldReturnSecondPageOfBooks() throws Exception {

        bookJpaRepository.save(createBook("Book A", BookGenre.values()[0]));
        bookJpaRepository.save(createBook("Book B", BookGenre.values()[0]));
        bookJpaRepository.save(createBook("Book C", BookGenre.values()[0]));

        mockMvc.perform(get("/api/books")
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Book C"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void shouldReturnEmptyPageWhenRequestedPageIsOutOfRange()
            throws Exception {

        bookJpaRepository.save(createBook("Book A", BookGenre.values()[0]));

        mockMvc.perform(get("/api/books")
                        .param("page", "5")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.empty").value(true));
    }


    @Test
    void shouldLimitPageSizeToMaximumAllowedValue() throws Exception {

        for (int i = 1; i <= 105; i++) {
            bookJpaRepository.save(
                    createBook("Book " + i, BookGenre.values()[0])
            );
        }

        mockMvc.perform(get("/api/books")
                        .param("page", "0")
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(100))
                .andExpect(jsonPath("$.size").value(100))
                .andExpect(jsonPath("$.totalElements").value(105))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void shouldReturnBadRequestWhenPageIsNegative() throws Exception {

        mockMvc.perform(get("/api/books")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnBadRequestWhenPageSizeIsZero() throws Exception {

        mockMvc.perform(get("/api/books")
                        .param("size", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnBadRequestWhenPageSizeIsNegative() throws Exception {

        mockMvc.perform(get("/api/books")
                        .param("size", "-5"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldSortBooksByTitleDescending() throws Exception {

        bookJpaRepository.save(createBook("Clean Code", BookGenre.values()[0]));
        bookJpaRepository.save(createBook("Effective Java", BookGenre.values()[0]));

        mockMvc.perform(get("/api/books")
                        .param("sortBy", "title")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title")
                        .value("Effective Java"))
                .andExpect(jsonPath("$.content[1].title")
                        .value("Clean Code"));
    }


    @Test
    void shouldReturnBadRequestWhenSortFieldIsInvalid() throws Exception {

        mockMvc.perform(get("/api/books")
                        .param("sortBy", "invalidField"))
                .andExpect(status().isBadRequest());
    }


    @Test
    void shouldReturnBadRequestWhenSortDirectionIsInvalid() throws Exception {

        mockMvc.perform(get("/api/books")
                        .param("sortBy", "title")
                        .param("direction", "random"))
                .andExpect(status().isBadRequest());
    }

    // ---------------- FILTER BOOKS BY GENRE ----------------

    @Test
    void shouldGetBooksByGenre() throws Exception {

        BookGenre genre = BookGenre.values()[0];

        bookJpaRepository.save(createBook("Clean Code", genre));

        mockMvc.perform(get("/api/books")
                        .param("genre", genre.name()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].title")
                        .value("Clean Code"))
                .andExpect(jsonPath("$.content[0].genre")
                        .value(genre.name()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void shouldFilterBooksByGenreWithPagination() throws Exception {

        BookGenre genre = BookGenre.values()[0];

        bookJpaRepository.save(createBook("Book A", genre));
        bookJpaRepository.save(createBook("Book B", genre));
        bookJpaRepository.save(createBook("Book C", genre));

        mockMvc.perform(get("/api/books")
                        .param("genre", genre.name())
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(2));
    }

    // ---------------- GET BOOK BY ID ----------------

    @Test
    void shouldGetBookById() throws Exception {

        Book savedBook = bookJpaRepository.save(
                createBook("Clean Code", BookGenre.values()[0])
        );

        mockMvc.perform(get("/api/books/{id}", savedBook.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedBook.getId()))
                .andExpect(jsonPath("$.title").value("Clean Code"))
                .andExpect(jsonPath("$.author")
                        .value("Robert C. Martin"))
                .andExpect(jsonPath("$.price").value(500.00))
                .andExpect(jsonPath("$.availableQuantity").value(10));
    }

    @Test
    void shouldReturnNotFoundWhenBookDoesNotExist() throws Exception {

        mockMvc.perform(get("/api/books/{id}", 99999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }

    // ---------------- ADD BOOK ----------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldAddBookSuccessfully() throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Effective Java"))
                .andExpect(jsonPath("$.author").value("Joshua Bloch"))
                .andExpect(jsonPath("$.price").value(600.00))
                .andExpect(jsonPath("$.availableQuantity").value(15));

        assertThat(bookJpaRepository.findAll())
                .anyMatch(book ->
                        book.getTitle().equals("Effective Java"));
    }

    // ---------------- UPDATE BOOK ----------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldUpdateBookSuccessfully() throws Exception {

        Book savedBook = bookJpaRepository.save(
                createBook("Clean Code", BookGenre.values()[0])
        );

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                20
        );

        mockMvc.perform(put("/api/books/{id}", savedBook.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedBook.getId()))
                .andExpect(jsonPath("$.title").value("Effective Java"))
                .andExpect(jsonPath("$.author").value("Joshua Bloch"))
                .andExpect(jsonPath("$.price").value(600.00))
                .andExpect(jsonPath("$.availableQuantity").value(20))
                .andExpect(jsonPath("$.genre")
                        .value(BookGenre.values()[0].name()));

        Book updatedBook = bookJpaRepository.findById(savedBook.getId())
                .orElseThrow();

        assertThat(updatedBook.getTitle()).isEqualTo("Effective Java");
        assertThat(updatedBook.getAuthor()).isEqualTo("Joshua Bloch");
        assertThat(updatedBook.getPrice()).isEqualByComparingTo("600.00");
        assertThat(updatedBook.getAvailableQuantity()).isEqualTo(20);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnNotFoundWhenUpdatingNonExistingBook() throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                20
        );

        mockMvc.perform(put("/api/books/{id}", 99999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenUpdatingBookWithBlankTitle()
            throws Exception {

        String request = validBookRequest(
                "",
                "Joshua Bloch",
                "600.00",
                20
        );

        mockMvc.perform(put("/api/books/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenUpdatingBookWithInvalidPrice()
            throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "0",
                20
        );

        mockMvc.perform(put("/api/books/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------------- VALIDATION EXCEPTIONS ----------------

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenTitleIsBlank() throws Exception {

        String request = validBookRequest(
                "",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("title: Title is required"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenAuthorIsBlank() throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "",
                "600.00",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenPriceIsZero() throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "0",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenQuantityIsNegative() throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                -1
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnBadRequestWhenGenreIsMissing() throws Exception {

        String request = """
                {
                    "title": "Effective Java",
                    "author": "Joshua Bloch",
                    "price": 600.00,
                    "availableQuantity": 15
                }
                """;

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---------------- SECURITY TESTS ----------------

    @Test
    void shouldReturnUnauthorizedWhenUserIsNotAuthenticated()
            throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void shouldReturnForbiddenWhenUserTriesToAddBook()
            throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(post("/api/books")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnUnauthorizedWhenUnauthenticatedUserUpdatesBook()
            throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(put("/api/books/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void shouldReturnForbiddenWhenUserTriesToUpdateBook()
            throws Exception {

        String request = validBookRequest(
                "Effective Java",
                "Joshua Bloch",
                "600.00",
                15
        );

        mockMvc.perform(put("/api/books/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());
    }

    // ---------------- HELPER METHODS ----------------

    private Book createBook(String title, BookGenre genre) {

        return Book.builder()
                .title(title)
                .author("Robert C. Martin")
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .genre(genre)
                .build();
    }

    private String validBookRequest(
            String title,
            String author,
            String price,
            int quantity
    ) {
        return """
                {
                    "title": "%s",
                    "author": "%s",
                    "price": %s,
                    "availableQuantity": %d,
                    "genre": "%s"
                }
                """.formatted(
                title,
                author,
                price,
                quantity,
                BookGenre.values()[0].name()
        );
    }
}