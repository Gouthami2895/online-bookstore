package com.bookstore.backend.controller;

import com.bookstore.backend.dto.BookResponse;
import com.bookstore.backend.dto.PageResponse;
import com.bookstore.backend.service.BookService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/books")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    public PageResponse<BookResponse> getAllBooks(
            @PageableDefault(size = 20, sort = {"title", "id"}, direction = Sort.Direction.ASC)
            Pageable pageable,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        validatePagination(page, size);
        return PageResponse.from(bookService.getAllBooks(pageable, search));
    }

    private void validatePagination(Integer page, Integer size) {
        if ((page != null && page < 0) || (size != null && size < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be positive");
        }
    }
}
