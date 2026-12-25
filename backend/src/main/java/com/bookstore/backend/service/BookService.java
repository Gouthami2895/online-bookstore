package com.bookstore.backend.service;

import com.bookstore.backend.dto.BookResponse;
import com.bookstore.backend.entity.Book;
import com.bookstore.backend.repository.BookRepository;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@Service
public class BookService {

    private static final Set<String> SORT_FIELDS =
            Set.of("id", "title", "author", "price", "stockQuantity");

    private final BookRepository bookRepository;

    public BookService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @Transactional(readOnly = true)
    public Page<BookResponse> getAllBooks(Pageable pageable, String search) {
        Pageable bounded = boundedPageable(pageable, Sort.by("title").ascending());
        String normalizedSearch = search == null ? "" : search.trim();
        if (normalizedSearch.isEmpty()) {
            return bookRepository.findAll(bounded).map(this::toBookResponse);
        }
        return bookRepository.searchByTitleOrAuthor(normalizedSearch, bounded)
                .map(this::toBookResponse);
    }

    private Pageable boundedPageable(Pageable pageable, Sort defaultSort) {
        if (pageable.getPageNumber() < 0 || pageable.getPageSize() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be positive");
        }
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : defaultSort;
        if (sort.stream().anyMatch(order -> !SORT_FIELDS.contains(order.getProperty()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported book sort property");
        }
        if (sort.stream().noneMatch(order -> order.getProperty().equals("id"))) {
            sort = sort.and(Sort.by("id").ascending());
        }
        return PageRequest.of(pageable.getPageNumber(),
                Math.max(1, Math.min(pageable.getPageSize(), 100)), sort);
    }

    private BookResponse toBookResponse(Book book) {
        return new BookResponse(
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getPrice(),
                book.getStockQuantity()
        );
    }
}
