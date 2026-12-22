package com.example.bookstore.controller;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.enums.BookGenre;
import com.example.bookstore.exception.BookNotFoundException;
import com.example.bookstore.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(
        name = "Books",
        description = "APIs for managing books in the bookstore")
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @Operation(
            summary = "Get all books or filter by genre",
            description = "Retrieves a list of all books or filters them by the specified genre"
    )
    @GetMapping
    public ResponseEntity<List<BookResponse>> getBooks(
            @RequestParam(required = false) BookGenre genre) {

        if (genre != null) {
            return ResponseEntity.ok(bookService.getBooksByGenre(genre));
        }

        return ResponseEntity.ok(bookService.getAllBooks());
    }

    @Operation(
            summary = "Get a book by ID",
            description = "Retrieves the details of a book by its ID"
    )
    @GetMapping("/{id}")
    public ResponseEntity<BookResponse> getBookById(@PathVariable Long id) throws BookNotFoundException {
        BookResponse book = bookService.getBookById(id);
        return ResponseEntity.ok(book);
    }

    @Operation(
            summary = "Add a new book",
            description = "Adds a new book to the bookstore"
    )
    @SecurityRequirement(name = "basicAuth")
    @PostMapping
    public ResponseEntity<BookResponse> addBook(@Valid @RequestBody BookRequest bookRequest) {
        BookResponse createdBook = bookService.addBook(bookRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdBook);
    }

    @Operation(
            summary = "Update an existing book",
            description = "Updates the details of an existing book. Admin access only."
    )
    @SecurityRequirement(name = "basicAuth")
    @PutMapping("/{id}")
    public ResponseEntity<BookResponse> updateBook(
            @PathVariable Long id,
            @Valid @RequestBody BookRequest bookRequest
    ) {
        BookResponse updatedBook = bookService.updateBook(id, bookRequest);
        return ResponseEntity.ok(updatedBook);
    }
}