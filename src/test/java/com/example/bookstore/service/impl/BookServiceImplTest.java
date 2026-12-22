
package com.example.bookstore.service.impl;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.exception.BookNotFoundException;
import com.example.bookstore.mapper.BookMapper;
import com.example.bookstore.repo.BookJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {

    @Mock
    private BookJpaRepository repository;

    @Mock
    private BookMapper mapper;

    private BookServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BookServiceImpl(repository, mapper);
    }

    // ---------------- GET ALL BOOKS ----------------

    @Test
    void getAllBooksMapsEachBookInOrder() {

        Pageable pageable = PageRequest.of(0, 10);

        Book first = Book.builder().id(1L).build();
        Book second = Book.builder().id(2L).build();

        BookResponse firstResponse = response(1L);
        BookResponse secondResponse = response(2L);

        Page<Book> bookPage = new PageImpl<>(
                List.of(first, second),
                pageable,
                2
        );

        when(repository.findAll(pageable)).thenReturn(bookPage);
        when(mapper.toResponse(first)).thenReturn(firstResponse);
        when(mapper.toResponse(second)).thenReturn(secondResponse);

        Page<BookResponse> result = service.getAllBooks(pageable);

        assertEquals(
                List.of(firstResponse, secondResponse),
                result.getContent()
        );

        assertEquals(2, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals(0, result.getNumber());

        verify(repository).findAll(pageable);
        verify(mapper).toResponse(first);
        verify(mapper).toResponse(second);
    }

    @Test
    void getAllBooksReturnsEmptyPage() {

        Pageable pageable = PageRequest.of(0, 10);

        Page<Book> emptyPage = Page.empty(pageable);

        when(repository.findAll(pageable)).thenReturn(emptyPage);

        Page<BookResponse> result = service.getAllBooks(pageable);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());

        verifyNoInteractions(mapper);
    }

    @Test
    void getAllBooksReturnsRequestedPageMetadata() {

        Pageable pageable = PageRequest.of(1, 2);

        Book book = Book.builder().id(3L).build();
        BookResponse bookResponse = response(3L);

        Page<Book> bookPage = new PageImpl<>(
                List.of(book),
                pageable,
                3
        );

        when(repository.findAll(pageable)).thenReturn(bookPage);
        when(mapper.toResponse(book)).thenReturn(bookResponse);

        Page<BookResponse> result = service.getAllBooks(pageable);

        assertEquals(1, result.getNumber());
        assertEquals(2, result.getSize());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertTrue(result.isLast());
    }

    // ---------------- GET BOOK BY ID ----------------

    @Test
    void getBookByIdMapsFoundBook() {

        Book book = Book.builder().id(1L).build();
        BookResponse response = response(1L);

        when(repository.findById(1L)).thenReturn(Optional.of(book));
        when(mapper.toResponse(book)).thenReturn(response);

        assertSame(response, service.getBookById(1L));
    }

    @Test
    void getBookByIdThrowsForMissingBook() {

        when(repository.findById(99L)).thenReturn(Optional.empty());

        BookNotFoundException ex = assertThrows(
                BookNotFoundException.class,
                () -> service.getBookById(99L)
        );

        assertEquals("Book not found with id: 99", ex.getMessage());

        verifyNoInteractions(mapper);
    }

    // ---------------- FILTER BOOKS BY GENRE ----------------

    @Test
    void getBooksByGenreMapsMatchingBooks() {

        Pageable pageable = PageRequest.of(0, 10);

        Book book = Book.builder()
                .id(1L)
                .genre(BookGenre.FICTION)
                .build();

        BookResponse bookResponse = response(1L);

        Page<Book> bookPage = new PageImpl<>(
                List.of(book),
                pageable,
                1
        );

        when(repository.findByGenre(BookGenre.FICTION, pageable))
                .thenReturn(bookPage);

        when(mapper.toResponse(book)).thenReturn(bookResponse);

        Page<BookResponse> result = service.getBooksByGenre(
                BookGenre.FICTION,
                pageable
        );

        assertEquals(List.of(bookResponse), result.getContent());
        assertEquals(1, result.getTotalElements());

        verify(repository).findByGenre(BookGenre.FICTION, pageable);
        verify(mapper).toResponse(book);
    }

    @Test
    void getBooksByGenreReturnsEmptyPage() {

        Pageable pageable = PageRequest.of(0, 10);

        when(repository.findByGenre(BookGenre.FICTION, pageable))
                .thenReturn(Page.empty(pageable));

        Page<BookResponse> result = service.getBooksByGenre(
                BookGenre.FICTION,
                pageable
        );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());

        verifyNoInteractions(mapper);
    }

    @Test
    void getBooksByGenrePreservesPaginationMetadata() {

        Pageable pageable = PageRequest.of(1, 2);

        Book book = Book.builder().id(3L).build();
        BookResponse bookResponse = response(3L);

        Page<Book> bookPage = new PageImpl<>(
                List.of(book),
                pageable,
                3
        );

        when(repository.findByGenre(BookGenre.FICTION, pageable))
                .thenReturn(bookPage);

        when(mapper.toResponse(book)).thenReturn(bookResponse);

        Page<BookResponse> result = service.getBooksByGenre(
                BookGenre.FICTION,
                pageable
        );

        assertEquals(1, result.getNumber());
        assertEquals(2, result.getSize());
        assertEquals(3, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertTrue(result.isLast());
    }

    // ---------------- ADD BOOK ----------------

    @Test
    void addBookMapsAndSavesEntityThenMapsSavedBook() {

        BookRequest request = new BookRequest(
                "Title",
                "Author",
                new BigDecimal("10.00"),
                3,
                BookGenre.FICTION
        );

        Book book = Book.builder().title("Title").build();
        Book saved = Book.builder().id(1L).title("Title").build();
        BookResponse response = response(1L);

        when(mapper.toEntity(request)).thenReturn(book);
        when(repository.save(book)).thenReturn(saved);
        when(mapper.toResponse(saved)).thenReturn(response);

        assertSame(response, service.addBook(request));

        verify(repository).save(book);
        verify(mapper).toResponse(saved);
    }

    // ---------------- UPDATE BOOK ----------------

    @Test
    void updateBookUpdatesExistingBookSuccessfully() {

        Long bookId = 1L;

        BookRequest request = new BookRequest(
                "Effective Java",
                "Joshua Bloch",
                new BigDecimal("600.00"),
                20,
                BookGenre.FICTION
        );

        Book existingBook = Book.builder()
                .id(bookId)
                .title("Clean Code")
                .author("Robert C. Martin")
                .build();

        BookResponse expectedResponse = new BookResponse(
                bookId,
                "Effective Java",
                "Joshua Bloch",
                new BigDecimal("600.00"),
                20,
                BookGenre.FICTION
        );

        when(repository.findById(bookId))
                .thenReturn(Optional.of(existingBook));

        when(repository.save(existingBook))
                .thenReturn(existingBook);

        when(mapper.toResponse(existingBook))
                .thenReturn(expectedResponse);

        BookResponse result = service.updateBook(bookId, request);

        assertSame(expectedResponse, result);

        verify(repository).findById(bookId);
        verify(mapper).updateEntity(request, existingBook);
        verify(repository).save(existingBook);
        verify(mapper).toResponse(existingBook);
    }

    @Test
    void updateBookThrowsExceptionWhenBookDoesNotExist() {

        Long bookId = 99L;

        BookRequest request = new BookRequest(
                "Effective Java",
                "Joshua Bloch",
                new BigDecimal("600.00"),
                20,
                BookGenre.FICTION
        );

        when(repository.findById(bookId))
                .thenReturn(Optional.empty());

        BookNotFoundException exception = assertThrows(
                BookNotFoundException.class,
                () -> service.updateBook(bookId, request)
        );

        assertEquals(
                "Book not found with id: 99",
                exception.getMessage()
        );

        verify(repository, never()).save(any(Book.class));
        verify(mapper, never()).updateEntity(any(), any());
        verify(mapper, never()).toResponse(any());
    }

    @Test
    void updateBookDoesNotSaveWhenMappingFails() {

        Long bookId = 1L;

        BookRequest request = new BookRequest(
                "Effective Java",
                "Joshua Bloch",
                BigDecimal.ONE,
                10,
                BookGenre.FICTION
        );

        Book existingBook = Book.builder()
                .id(bookId)
                .build();

        IllegalStateException failure =
                new IllegalStateException("Mapping failure");

        when(repository.findById(bookId))
                .thenReturn(Optional.of(existingBook));

        doThrow(failure)
                .when(mapper).updateEntity(request, existingBook);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateBook(bookId, request)
        );

        assertSame(failure, exception);

        verify(repository, never()).save(any(Book.class));
        verify(mapper, never()).toResponse(any());
    }

    @Test
    void updateBookPropagatesSaveFailure() {

        Long bookId = 1L;

        BookRequest request = new BookRequest(
                "Effective Java",
                "Joshua Bloch",
                BigDecimal.ONE,
                10,
                BookGenre.FICTION
        );

        Book existingBook = Book.builder()
                .id(bookId)
                .build();

        IllegalStateException failure =
                new IllegalStateException("Database save failure");

        when(repository.findById(bookId))
                .thenReturn(Optional.of(existingBook));

        when(repository.save(existingBook))
                .thenThrow(failure);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.updateBook(bookId, request)
        );

        assertSame(failure, exception);

        verify(mapper).updateEntity(request, existingBook);
        verify(mapper, never()).toResponse(any());
    }

    // ---------------- EXCEPTION HANDLING ----------------

    @Test
    void repositoryExceptionsPropagateFromEachRead() {

        Pageable pageable = PageRequest.of(0, 10);

        IllegalStateException failure =
                new IllegalStateException("Database failure");

        when(repository.findAll(pageable)).thenThrow(failure);

        when(repository.findById(1L)).thenThrow(failure);

        when(repository.findByGenre(BookGenre.FICTION, pageable))
                .thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.getAllBooks(pageable)
                )
        );

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.getBookById(1L)
                )
        );

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.getBooksByGenre(
                                BookGenre.FICTION,
                                pageable
                        )
                )
        );

        verifyNoInteractions(mapper);
    }

    @Test
    void mappingFailureStopsBookCreation() {

        BookRequest request = new BookRequest(
                "Title",
                "Author",
                BigDecimal.ONE,
                1,
                BookGenre.FICTION
        );

        IllegalStateException failure =
                new IllegalStateException("Mapping failure");

        when(mapper.toEntity(request)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.addBook(request)
                )
        );

        verifyNoInteractions(repository);
    }

    @Test
    void saveFailureDoesNotMapResponse() {

        BookRequest request = new BookRequest(
                "Title",
                "Author",
                BigDecimal.ONE,
                1,
                BookGenre.FICTION
        );

        Book book = Book.builder().build();

        IllegalStateException failure =
                new IllegalStateException("Save failure");

        when(mapper.toEntity(request)).thenReturn(book);
        when(repository.save(book)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.addBook(request)
                )
        );

        verify(mapper, never()).toResponse(any());
    }

    @Test
    void responseMappingFailurePropagates() {

        Book book = Book.builder().id(1L).build();

        IllegalStateException failure =
                new IllegalStateException("Mapping failure");

        when(repository.findById(1L)).thenReturn(Optional.of(book));
        when(mapper.toResponse(book)).thenThrow(failure);

        assertSame(
                failure,
                assertThrows(
                        IllegalStateException.class,
                        () -> service.getBookById(1L)
                )
        );
    }

    // ---------------- HELPER METHOD ----------------

    private BookResponse response(Long id) {
        return new BookResponse(
                id,
                "Title",
                "Author",
                BigDecimal.ONE,
                1,
                BookGenre.FICTION
        );
    }
}