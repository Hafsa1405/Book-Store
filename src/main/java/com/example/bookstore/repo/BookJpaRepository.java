package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookJpaRepository extends JpaRepository<Book, Long> {
    Page<Book> findByGenre(BookGenre genre, Pageable pageable);
}
