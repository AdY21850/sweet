package com.example.sweet.dto;

public record PaymentIntentResponse(
        Long orderId,
        String paymentIntentId,
        String clientSecret
) {}