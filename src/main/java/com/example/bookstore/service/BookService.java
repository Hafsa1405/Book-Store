package com.example.bookstore.service;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.exception.BookNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BookService {
    Page<BookResponse> getAllBooks(Pageable pageable);
    BookResponse getBookById(Long id) throws BookNotFoundException;
    Page<BookResponse> getBooksByGenre(BookGenre genre, Pageable pageable);
    BookResponse addBook(BookRequest request);
    BookResponse updateBook(Long id, BookRequest bookRequest);
}