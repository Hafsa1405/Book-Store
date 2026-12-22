package com.example.bookstore.mapper;

import com.example.bookstore.dto.book.BookRequest;
import com.example.bookstore.dto.book.BookResponse;
import com.example.bookstore.entity.Book;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")
public interface BookMapper {

    BookResponse toResponse(Book book);

    Book toEntity(BookRequest request);
    @Mapping(target = "id", ignore = true)
    void updateEntity(BookRequest request, @MappingTarget Book book);
}