
package com.example.sweet.controller;

import com.example.sweet.dto.PaymentIntentResponse;
import com.example.sweet.model.Order;
import com.example.sweet.service.OrderService;

import com.stripe.exception.StripeException;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // ==========================================
    // USER: CREATE PAYMENT
    // ==========================================

    @PostMapping("/place")
    @PreAuthorize("hasRole('USER')")
    public PaymentIntentResponse placeOrder(
            Authentication authentication
    ) throws StripeException {

        String email = authentication.getName();

        return orderService.createPaymentIntentForCart(email);
    }

    // ==========================================
    // USER: VIEW ORDER HISTORY
    // ==========================================

    @GetMapping("/my")
    @PreAuthorize("hasRole('USER')")
    public List<Order> getMyOrders(
            Authentication authentication
    ) {

        String email = authentication.getName();

        return orderService.getOrdersForUser(email);
    }

    // ==========================================
    // ADMIN: VIEW ALL ORDERS
    // ==========================================

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Order> getAllOrders() {
        return orderService.getAllOrders();
    }
}
