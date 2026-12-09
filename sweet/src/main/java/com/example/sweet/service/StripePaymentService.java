
package com.example.sweet.service;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class StripePaymentService {

    private final StripeClient stripeClient;

    public StripePaymentService(StripeClient stripeClient) {
        this.stripeClient = stripeClient;
    }

    public PaymentIntent createPaymentIntent(
            Long orderId,
            BigDecimal amount
    ) throws StripeException {

        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Invalid payment amount");
        }

        // INR amount converted to paise
        long amountInPaise = amount
                .movePointRight(2)
                .setScale(0, RoundingMode.UNNECESSARY)
                .longValueExact();

        PaymentIntentCreateParams params =
                PaymentIntentCreateParams.builder()
                        .setAmount(amountInPaise)
                        .setCurrency("inr")
                        .setAutomaticPaymentMethods(
                                PaymentIntentCreateParams.AutomaticPaymentMethods
                                        .builder()
                                        .setEnabled(true)
                                        .build()
                        )
                        .putMetadata("order_id", orderId.toString())
                        .build();

        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey("sweet-order-" + orderId)
                .build();

        return stripeClient.v1()
                .paymentIntents()
                .create(params, options);
    }
}
