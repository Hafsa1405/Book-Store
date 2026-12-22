package com.example.bookstore.service;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.exception.BookNotFoundException;

import java.util.List;

public interface BookService {
    List<BookResponse> getAllBooks();
    BookResponse getBookById(Long id) throws BookNotFoundException;
    List<BookResponse> getBooksByGenre(BookGenre genre);
    BookResponse addBook(BookRequest request);
    BookResponse updateBook(Long id, BookRequest bookRequest);
}