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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {
    @Mock private BookJpaRepository repository;
    @Mock private BookMapper mapper;
    private BookServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BookServiceImpl(repository, mapper);
    }

    @Test
    void getAllBooksMapsEachBookInOrder() {
        Book first = Book.builder().id(1L).build();
        Book second = Book.builder().id(2L).build();
        BookResponse firstResponse = response(1L);
        BookResponse secondResponse = response(2L);
        when(repository.findAll()).thenReturn(List.of(first, second));
        when(mapper.toResponse(first)).thenReturn(firstResponse);
        when(mapper.toResponse(second)).thenReturn(secondResponse);

        assertEquals(List.of(firstResponse, secondResponse), service.getAllBooks());
    }

    @Test
    void getAllBooksReturnsEmptyList() {
        when(repository.findAll()).thenReturn(List.of());
        assertTrue(service.getAllBooks().isEmpty());
        verifyNoInteractions(mapper);
    }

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
        BookNotFoundException ex = assertThrows(BookNotFoundException.class, () -> service.getBookById(99L));
        assertEquals("Book not found with id: 99", ex.getMessage());
        verifyNoInteractions(mapper);
    }

    @Test
    void getBooksByGenreMapsMatchingBooks() {
        Book book = Book.builder().id(1L).genre(BookGenre.FICTION).build();
        BookResponse response = response(1L);
        when(repository.findByGenre(BookGenre.FICTION)).thenReturn(List.of(book));
        when(mapper.toResponse(book)).thenReturn(response);
        assertEquals(List.of(response), service.getBooksByGenre(BookGenre.FICTION));
    }

    @Test
    void getBooksByGenreReturnsEmptyList() {
        when(repository.findByGenre(BookGenre.FICTION)).thenReturn(List.of());
        assertTrue(service.getBooksByGenre(BookGenre.FICTION).isEmpty());
        verifyNoInteractions(mapper);
    }

    @Test
    void addBookMapsAndSavesEntityThenMapsSavedBook() {
        BookRequest request = new BookRequest("Title", "Author", new BigDecimal("10.00"), 3, BookGenre.FICTION);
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

    @Test
    void repositoryExceptionsPropagateFromEachRead() {
        IllegalStateException failure = new IllegalStateException("database failure");
        when(repository.findAll()).thenThrow(failure);
        when(repository.findById(1L)).thenThrow(failure);
        when(repository.findByGenre(BookGenre.FICTION)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, service::getAllBooks));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.getBookById(1L)));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.getBooksByGenre(BookGenre.FICTION)));
        verifyNoInteractions(mapper);
    }

    @Test
    void mappingFailureStopsBookCreation() {
        BookRequest request = new BookRequest("Title", "Author", BigDecimal.ONE, 1, BookGenre.FICTION);
        IllegalStateException failure = new IllegalStateException("mapping failure");
        when(mapper.toEntity(request)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.addBook(request)));
        verifyNoInteractions(repository);
    }

    @Test
    void saveFailureDoesNotMapResponse() {
        BookRequest request = new BookRequest("Title", "Author", BigDecimal.ONE, 1, BookGenre.FICTION);
        Book book = Book.builder().build();
        IllegalStateException failure = new IllegalStateException("save failure");
        when(mapper.toEntity(request)).thenReturn(book);
        when(repository.save(book)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.addBook(request)));
        verify(mapper, never()).toResponse(any());
    }

    @Test
    void responseMappingFailurePropagates() {
        Book book = Book.builder().id(1L).build();
        IllegalStateException failure = new IllegalStateException("mapping failure");
        when(repository.findById(1L)).thenReturn(Optional.of(book));
        when(mapper.toResponse(book)).thenThrow(failure);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.getBookById(1L)));
    }

    private BookResponse response(Long id) {
        return new BookResponse(id, "Title", "Author", BigDecimal.ONE, 1, BookGenre.FICTION);
    }
}