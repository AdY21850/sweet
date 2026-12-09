
package com.example.sweet.controller;

import com.stripe.model.PaymentIntent;
import com.example.sweet.service.OrderService;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.model.StripeObject;
import com.stripe.model.PaymentIntent;
import com.stripe.net.Webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stripe")
public class StripeWebhookController {

    private final OrderService orderService;

    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    public StripeWebhookController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false)
            String signature
    ) {

        Event event;

        try {
            event = Webhook.constructEvent(
                    payload,
                    signature,
                    webhookSecret
            );

        } catch (SignatureVerificationException e) {
            return ResponseEntity.badRequest()
                    .body("Invalid Stripe signature");
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body("Invalid webhook payload");
        }

        try {
            String eventType = event.getType();

            if (eventType.equals("payment_intent.succeeded")
                    || eventType.equals("payment_intent.canceled")) {

                StripeObject stripeObject = event
                        .getDataObjectDeserializer()
                        .getObject()
                        .orElse(null);

                if (!(stripeObject instanceof PaymentIntent)) {
                    return ResponseEntity.badRequest()
                            .body("Unable to deserialize PaymentIntent");
                }

                PaymentIntent paymentIntent =
                        (PaymentIntent) stripeObject;

                if (eventType.equals("payment_intent.succeeded")) {
                    orderService.handlePaymentSucceeded(
                            paymentIntent.getId()
                    );
                }

                if (eventType.equals("payment_intent.canceled")) {
                    orderService.handlePaymentCanceled(
                            paymentIntent.getId()
                    );
                }
            }

            return ResponseEntity.ok("Webhook processed");

        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body("Webhook processing failed");
        }
    }
}
