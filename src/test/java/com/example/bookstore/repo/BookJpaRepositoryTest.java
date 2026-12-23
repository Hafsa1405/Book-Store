package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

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

    // ---------------- FIND ALL BOOKS ----------------

    @Test
    void shouldFindAllBooks() {

        bookJpaRepository.save(book);

        Book secondBook = createBook(
                "Effective Java",
                BookGenre.values()[0]
        );

        bookJpaRepository.save(secondBook);

        List<Book> books = bookJpaRepository.findAll();

        assertThat(books).hasSize(2);
    }

    // ---------------- PAGINATION ----------------

    @Test
    void shouldFindBooksWithPagination() {

        bookJpaRepository.save(book);

        bookJpaRepository.save(
                createBook("Effective Java", BookGenre.values()[0])
        );

        bookJpaRepository.save(
                createBook("Java Concurrency", BookGenre.values()[0])
        );

        Pageable pageable = PageRequest.of(0, 2);

        Page<Book> result = bookJpaRepository.findAll(pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isZero();
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.isFirst()).isTrue();
        assertThat(result.isLast()).isFalse();
    }

    @Test
    void shouldFindSecondPageOfBooks() {

        bookJpaRepository.save(book);

        bookJpaRepository.save(
                createBook("Effective Java", BookGenre.values()[0])
        );

        bookJpaRepository.save(
                createBook("Java Concurrency", BookGenre.values()[0])
        );

        Pageable pageable = PageRequest.of(1, 2);

        Page<Book> result = bookJpaRepository.findAll(pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.isLast()).isTrue();
    }

    @Test
    void shouldReturnEmptyPageWhenPageIsOutOfRange() {

        bookJpaRepository.save(book);

        Pageable pageable = PageRequest.of(5, 2);

        Page<Book> result = bookJpaRepository.findAll(pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalPages()).isEqualTo(1);
    }

    @Test
    void shouldFindBooksSortedByTitleAscending() {

        bookJpaRepository.save(
                createBook("Effective Java", BookGenre.values()[0])
        );

        bookJpaRepository.save(
                createBook("Clean Code", BookGenre.values()[0])
        );

        Pageable pageable = PageRequest.of(
                0,
                10,
                Sort.by("title").ascending()
        );

        Page<Book> result = bookJpaRepository.findAll(pageable);

        assertThat(result.getContent())
                .extracting(Book::getTitle)
                .containsExactly("Clean Code", "Effective Java");
    }

    // ---------------- FIND BOOKS BY GENRE ----------------

    @Test
    void shouldFindBooksByGenreWithPagination() {

        BookGenre genre = BookGenre.values()[0];

        bookJpaRepository.save(createBook("Book A", genre));
        bookJpaRepository.save(createBook("Book B", genre));
        bookJpaRepository.save(createBook("Book C", genre));

        Pageable pageable = PageRequest.of(0, 2);

        Page<Book> result =
                bookJpaRepository.findByGenre(genre, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);

        assertThat(result.getContent())
                .allMatch(b -> b.getGenre() == genre);
    }

    @Test
    void shouldReturnSecondPageWhenFilteringByGenre() {

        BookGenre genre = BookGenre.values()[0];

        bookJpaRepository.save(createBook("Book A", genre));
        bookJpaRepository.save(createBook("Book B", genre));
        bookJpaRepository.save(createBook("Book C", genre));

        Pageable pageable = PageRequest.of(1, 2);

        Page<Book> result =
                bookJpaRepository.findByGenre(genre, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.isLast()).isTrue();
    }

    @Test
    void shouldReturnEmptyPageWhenNoBooksMatchGenre() {

        BookGenre genre = BookGenre.values()[0];

        // Save no books.

        Pageable pageable = PageRequest.of(0, 10);

        Page<Book> result =
                bookJpaRepository.findByGenre(genre, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }

    // ---------------- UPDATE BOOK ----------------

    @Test
    void shouldUpdateExistingBook() {

        Book savedBook = bookJpaRepository.save(book);

        savedBook.setTitle("Updated Clean Code");
        savedBook.setAuthor("Updated Author");
        savedBook.setPrice(new BigDecimal("750.00"));
        savedBook.setAvailableQuantity(20);
        savedBook.setGenre(BookGenre.values()[0]);

        bookJpaRepository.save(savedBook);

        entityManager.flush();
        entityManager.clear();

        Book updatedBook = bookJpaRepository.findById(savedBook.getId())
                .orElseThrow();

        assertThat(updatedBook.getId()).isEqualTo(savedBook.getId());
        assertThat(updatedBook.getTitle()).isEqualTo("Updated Clean Code");
        assertThat(updatedBook.getAuthor()).isEqualTo("Updated Author");
        assertThat(updatedBook.getPrice())
                .isEqualByComparingTo("750.00");
        assertThat(updatedBook.getAvailableQuantity()).isEqualTo(20);
    }

    // ---------------- DELETE BOOK ----------------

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

    // ---------------- HELPER METHOD ----------------

    private Book createBook(String title, BookGenre genre) {

        return Book.builder()
                .title(title)
                .author("Test Author")
                .genre(genre)
                .price(new BigDecimal("500.00"))
                .availableQuantity(10)
                .build();
    }

    @Test
    void shouldFindBookByIdForUpdate() {

        Book savedBook = bookJpaRepository.saveAndFlush(book);

        Optional<Book> result =
                bookJpaRepository.findByIdForUpdate(savedBook.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(savedBook.getId());
        assertThat(result.get().getTitle()).isEqualTo("Clean Code");
    }

    @Test
    void shouldReturnEmptyWhenBookDoesNotExistForUpdate() {

        Optional<Book> result =
                bookJpaRepository.findByIdForUpdate(999L);

        assertThat(result).isEmpty();
    }
}
