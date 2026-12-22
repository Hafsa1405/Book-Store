package com.example.bookstore.service.impl;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.exception.BookNotFoundException;
import com.example.bookstore.mapper.BookMapper;
import com.example.bookstore.repo.BookJpaRepository;
import com.example.bookstore.service.BookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookServiceImpl implements BookService {

    private final BookJpaRepository bookJpaRepository;
    private final BookMapper bookMapper;

    @Override
    public List<BookResponse> getAllBooks() {
        List<BookResponse> books = bookJpaRepository.findAll().stream()
                .map(bookMapper::toResponse)
                .toList();

        log.debug("Retrieved all books. Count: {}", books.size());

        return books;
    }

    @Override
    public BookResponse getBookById(Long id) throws BookNotFoundException {
        return bookJpaRepository.findById(id)
                .map(bookMapper::toResponse)
                .orElseThrow(() -> {
                    log.warn("Book not found. BookId: {}", id);
                    return new BookNotFoundException(
                            "Book not found with id: " + id
                    );
                });
    }

    @Override
    public List<BookResponse> getBooksByGenre(BookGenre genre) {
        List<BookResponse> books = bookJpaRepository.findByGenre(genre).stream()
                .map(bookMapper::toResponse)
                .toList();

        log.debug("Retrieved books by genre. Genre: {}, Count: {}",
                genre, books.size());

        return books;
    }

    @Override
    public BookResponse addBook(BookRequest request) {
        Book book = bookMapper.toEntity(request);
        Book savedBook = bookJpaRepository.save(book);
        log.info("Book added successfully. BookId: {}", savedBook.getId());
        return bookMapper.toResponse(savedBook);
    }

    @Override
    public BookResponse updateBook(Long id, BookRequest bookRequest) {
        Book book = bookJpaRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Book not found for update. BookId: {}", id);
                    return new BookNotFoundException(
                            "Book not found with id: " + id
                    );
                });

        bookMapper.updateEntity(bookRequest, book);

        Book updatedBook = bookJpaRepository.save(book);

        log.info("Book updated successfully. BookId: {}", updatedBook.getId());

        return bookMapper.toResponse(updatedBook);
    }
}