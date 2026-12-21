package com.example.bookstore.repo;

import com.example.bookstore.entity.Book;
import com.example.bookstore.enums.BookGenre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookJpaRepository extends JpaRepository<Book, Long> {
    List<Book> findByGenre(BookGenre genre);
}
