package com.bookstore.backend.controller;

import com.bookstore.backend.dto.OrderResponse;
import com.bookstore.backend.dto.CheckoutConfirmationRequest;
import com.bookstore.backend.dto.PageResponse;
import com.bookstore.backend.service.OrderService;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(
            Principal principal,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CheckoutConfirmationRequest request) {

        return orderService.placeOrder(
                principal.getName(), request.paymentMethod(), idempotencyKey, request.cartVersion());
    }

    @GetMapping
    public PageResponse<OrderResponse> getOrders(
            Principal principal,
            @PageableDefault(size = 20, sort = {"createdAt", "id"}, direction = Sort.Direction.DESC)
            Pageable pageable,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        validatePagination(page, size);

        return PageResponse.from(orderService.getOrders(principal.getName(), pageable));
    }

    private void validatePagination(Integer page, Integer size) {
        if ((page != null && page < 0) || (size != null && size < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be positive");
        }
    }

    @GetMapping("/{id}")
    public OrderResponse getOrder(
            @PathVariable("id") Long id,
            Principal principal) {

        return orderService.getOrder(principal.getName(), id);
    }

    @PatchMapping("/{id}/cancel")
    public OrderResponse cancelOrder(
            @PathVariable("id") Long id,
            Principal principal) {

        return orderService.cancelOrder(principal.getName(), id);
    }
}
