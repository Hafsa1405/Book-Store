
package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BookJpaRepositoryTest {

    @Autowired
    private BookJpaRepository bookJpaRepository;

    @Autowired
    private EntityManager entityManager;

    private Book book;

    @BeforeEach
    void setUp() {
        book = Book.builder()
                .title("Clean Code")
                .author("Robert C. Martin")
                .genre(BookGenre.values()[0])
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .build();
    }

    @Test
    void shouldSaveBook() {
        Book savedBook = bookJpaRepository.save(book);

        assertThat(savedBook.getId()).isNotNull();
        assertThat(savedBook.getTitle()).isEqualTo("Clean Code");
    }

    @Test
    void shouldFindBookById() {
        Book savedBook = bookJpaRepository.save(book);

        Optional<Book> result =
                bookJpaRepository.findById(savedBook.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getTitle()).isEqualTo("Clean Code");
    }

    @Test
    void shouldFindAllBooks() {
        bookJpaRepository.save(book);

        Book secondBook = Book.builder()
                .title("Effective Java")
                .author("Joshua Bloch")
                .genre(BookGenre.values()[0])
                .price(new BigDecimal("600.00"))
                .availableQuantity(5)
                .build();

        bookJpaRepository.save(secondBook);

        List<Book> books = bookJpaRepository.findAll();

        assertThat(books).hasSize(2);
    }

    @Test
    void shouldFindBooksByGenre() {
        bookJpaRepository.save(book);

        List<Book> books =
                bookJpaRepository.findByGenre(book.getGenre());

        assertThat(books).isNotEmpty();
        assertThat(books)
                .allMatch(b -> b.getGenre() == book.getGenre());
    }

    @Test
    void shouldUpdateExistingBook() {
        // Save the original book
        Book savedBook = bookJpaRepository.save(book);

        // Update its fields
        savedBook.setTitle("Updated Clean Code");
        savedBook.setAuthor("Updated Author");
        savedBook.setPrice(new BigDecimal("750.00"));
        savedBook.setAvailableQuantity(20);
        savedBook.setGenre(BookGenre.values()[0]);

        bookJpaRepository.save(savedBook);

        // Flush and clear persistence context
        entityManager.flush();
        entityManager.clear();

        // Fetch the updated book from the database
        Book updatedBook = bookJpaRepository.findById(savedBook.getId())
                .orElseThrow();

        assertThat(updatedBook.getId()).isEqualTo(savedBook.getId());
        assertThat(updatedBook.getTitle()).isEqualTo("Updated Clean Code");
        assertThat(updatedBook.getAuthor()).isEqualTo("Updated Author");
        assertThat(updatedBook.getPrice())
                .isEqualByComparingTo("750.00");
        assertThat(updatedBook.getAvailableQuantity()).isEqualTo(20);
    }

    @Test
    void shouldDeleteBook() {
        Book savedBook = bookJpaRepository.save(book);

        bookJpaRepository.delete(savedBook);
        entityManager.flush();
        entityManager.clear();

        Optional<Book> result =
                bookJpaRepository.findById(savedBook.getId());

        assertThat(result).isEmpty();
    }
}