
package com.example.sweet.service;

import com.example.sweet.dto.PaymentIntentResponse;
import com.example.sweet.exception.ResourceNotFoundException;
import com.example.sweet.model.*;
import com.example.sweet.repository.*;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final SweetRepository sweetRepository;
    private final UserRepository userRepository;
    private final StripePaymentService stripePaymentService;

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            SweetRepository sweetRepository,
            UserRepository userRepository,
            StripePaymentService stripePaymentService
    ) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.sweetRepository = sweetRepository;
        this.userRepository = userRepository;
        this.stripePaymentService = stripePaymentService;
    }

    // ==========================================
    // CREATE PENDING ORDER + STRIPE PAYMENT
    // ==========================================

    @Transactional(rollbackFor = Exception.class)
    public PaymentIntentResponse createPaymentIntentForCart(String email)
            throws StripeException {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        // Prevent another pending checkout for this user
        boolean hasPendingOrder =
                orderRepository.existsByUserAndPaymentStatus(
                        user, "PENDING");

        if (hasPendingOrder) {
            throw new IllegalStateException(
                    "You already have a pending payment. Complete or resolve it first."
            );
        }

        Cart cart = cartRepository.findByUser(user)
                .orElseThrow(() ->
                        new IllegalStateException("Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Cart is empty");
        }

        Order order = new Order();
        order.setUser(user);
        order.setPaymentStatus("PENDING");

        BigDecimal total = BigDecimal.ZERO;

        // Validate cart and reserve inventory
        for (CartItem cartItem : cart.getItems()) {

            int requested = cartItem.getQuantity();

            if (requested <= 0) {
                throw new IllegalArgumentException(
                        "Invalid cart quantity");
            }

            Sweet sweet = sweetRepository
                    .findByIdForUpdate(cartItem.getSweet().getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Sweet not found"));

            if (!sweet.isActive()) {
                throw new IllegalStateException(
                        sweet.getName() + " is currently unavailable");
            }

            int available = sweet.getQuantity();

            if (available < requested) {

                String unit = available == 1 ? "unit" : "units";
                String verb = available == 1 ? "is" : "are";

                throw new IllegalStateException(
                        "Only " + available + " " + unit +
                                " of " + sweet.getName() +
                                " " + verb + " available. You selected " +
                                requested + "."
                );
            }

            // Reserve stock
            sweet.setQuantity(available - requested);
            sweetRepository.save(sweet);

            // Create order item
            BigDecimal unitPrice = BigDecimal
                    .valueOf(sweet.getPrice())
                    .setScale(2, RoundingMode.HALF_UP);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setSweet(sweet);
            orderItem.setQuantity(requested);
            orderItem.setPrice(unitPrice);

            order.getItems().add(orderItem);

            BigDecimal itemTotal = unitPrice.multiply(
                    BigDecimal.valueOf(requested));

            total = total.add(itemTotal);
        }

        // Delivery fee (must match CartActivity)
        BigDecimal deliveryFee = new BigDecimal("2.00");

// Add delivery fee to order total
        total = total.add(deliveryFee);

        order.setTotalPrice(
                total.setScale(2, RoundingMode.HALF_UP)
        );
        // Save order first to obtain its database ID
        Order savedOrder = orderRepository.save(order);

        // Create Stripe PaymentIntent
        PaymentIntent paymentIntent =
                stripePaymentService.createPaymentIntent(
                        savedOrder.getId(),
                        savedOrder.getTotalPrice()
                );

        // Store Stripe PaymentIntent ID
        savedOrder.setPaymentIntentId(paymentIntent.getId());

        orderRepository.save(savedOrder);

        // Return client secret to Android
        return new PaymentIntentResponse(
                savedOrder.getId(),
                paymentIntent.getId(),
                paymentIntent.getClientSecret()
        );
    }

    // ==========================================
    // USER: GET ORDER HISTORY
    // ==========================================

    public List<Order> getOrdersForUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        return orderRepository.findByUserOrderByCreatedAtDesc(user);
    }

    // ==========================================
    // ADMIN: GET ALL ORDERS
    // ==========================================

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }


    @Transactional
    public void handlePaymentSucceeded(String paymentIntentId) {

        Order order = orderRepository
                .findByPaymentIntentIdForUpdate(paymentIntentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (!"PENDING".equals(order.getPaymentStatus())) {
            return;
        }

        // Mark order as paid
        order.setPaymentStatus("PAID");
        orderRepository.save(order);

        // Remove only the quantities purchased from the cart
        Cart cart = cartRepository.findByUser(order.getUser())
                .orElse(null);

        if (cart == null) {
            return;
        }

        java.util.Iterator<CartItem> iterator =
                cart.getItems().iterator();

        while (iterator.hasNext()) {

            CartItem cartItem = iterator.next();

            for (OrderItem orderItem : order.getItems()) {

                if (cartItem.getSweet().getId()
                        .equals(orderItem.getSweet().getId())) {

                    int remaining = cartItem.getQuantity()
                            - orderItem.getQuantity();

                    if (remaining <= 0) {
                        iterator.remove();
                    } else {
                        cartItem.setQuantity(remaining);
                    }

                    break;
                }
            }
        }

        cartRepository.save(cart);
    }


    @Transactional
    public void handlePaymentCanceled(String paymentIntentId) {

        Order order = orderRepository
                .findByPaymentIntentIdForUpdate(paymentIntentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        // Prevent restoring stock more than once
        if (!"PENDING".equals(order.getPaymentStatus())) {
            return;
        }

        for (OrderItem item : order.getItems()) {

            Sweet sweet = sweetRepository
                    .findByIdForUpdate(item.getSweet().getId())
                    .orElseThrow(() ->
                            new ResourceNotFoundException("Sweet not found"));

            sweet.setQuantity(sweet.getQuantity() + item.getQuantity());
            sweetRepository.save(sweet);
        }

        order.setPaymentStatus("CANCELED");
        orderRepository.save(order);
    }
}
