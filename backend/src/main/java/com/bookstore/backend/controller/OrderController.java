package com.bookstore.backend.controller;

import com.bookstore.backend.dto.OrderResponse;
import com.bookstore.backend.service.OrderService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(Principal principal) {

        return orderService.placeOrder(principal.getName());
    }

    @GetMapping
    public List<OrderResponse> getOrders(Principal principal) {

        return orderService.getOrders(principal.getName());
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