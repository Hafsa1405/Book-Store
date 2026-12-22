
package com.example.bookstore.mapper;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class BookMapperTest {

    private final BookMapper mapper = Mappers.getMapper(BookMapper.class);

    @Test
    void mapsEveryBookFieldToResponse() {
        Book book = Book.builder()
                .id(7L)
                .title("Title")
                .author("Author")
                .price(new BigDecimal("12.50"))
                .availableQuantity(3)
                .genre(BookGenre.FICTION)
                .build();

        assertEquals(
                new BookResponse(7L, "Title", "Author",
                        new BigDecimal("12.50"), 3, BookGenre.FICTION),
                mapper.toResponse(book)
        );
    }

    @Test
    void mapsRequestToNewEntity() {
        BookRequest request = new BookRequest(
                "Title", "Author", new BigDecimal("12.50"),
                3, BookGenre.FICTION
        );

        Book book = mapper.toEntity(request);

        assertNotNull(book);
        assertNull(book.getId());
        assertEquals(request.title(), book.getTitle());
        assertEquals(request.author(), book.getAuthor());
        assertEquals(request.price(), book.getPrice());
        assertEquals(request.availableQuantity(), book.getAvailableQuantity());
        assertEquals(request.genre(), book.getGenre());
    }

    @Test
    void mapsNullSourcesToNullAndPreservesNullFields() {
        assertNull(mapper.toResponse(null));
        assertNull(mapper.toEntity(null));

        assertEquals(
                new BookResponse(null, null, null, null, null, null),
                mapper.toResponse(Book.builder().build())
        );

        Book book = mapper.toEntity(
                new BookRequest(null, null, null, null, null)
        );

        assertNull(book.getId());
        assertNull(book.getTitle());
        assertNull(book.getAuthor());
        assertNull(book.getPrice());
        assertNull(book.getAvailableQuantity());
        assertNull(book.getGenre());
    }

    @Test
    void updatesExistingBookFields() {
        Book existingBook = Book.builder()
                .id(7L)
                .title("Old Title")
                .author("Old Author")
                .price(new BigDecimal("100.00"))
                .availableQuantity(5)
                .genre(BookGenre.FICTION)
                .build();

        BookRequest request = new BookRequest(
                "Updated Title",
                "Updated Author",
                new BigDecimal("250.00"),
                15,
                BookGenre.FANTASY
        );

        mapper.updateEntity(request, existingBook);

        assertEquals(7L, existingBook.getId());
        assertEquals(request.title(), existingBook.getTitle());
        assertEquals(request.author(), existingBook.getAuthor());
        assertEquals(request.price(), existingBook.getPrice());
        assertEquals(request.availableQuantity(), existingBook.getAvailableQuantity());
        assertEquals(request.genre(), existingBook.getGenre());
    }

    @Test
    void updateEntityPreservesIdWhenRequestIsNull() {
        Book existingBook = Book.builder()
                .id(7L)
                .title("Existing Title")
                .author("Existing Author")
                .price(new BigDecimal("100.00"))
                .availableQuantity(5)
                .genre(BookGenre.FICTION)
                .build();

        mapper.updateEntity(null, existingBook);

        assertEquals(7L, existingBook.getId());
        assertEquals("Existing Title", existingBook.getTitle());
        assertEquals("Existing Author", existingBook.getAuthor());
    }
}