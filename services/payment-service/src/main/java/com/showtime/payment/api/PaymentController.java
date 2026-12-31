package com.showtime.payment.api;

import com.showtime.payment.api.PaymentDtos.CreatePaymentRequest;
import com.showtime.payment.api.PaymentDtos.MockPayRequest;
import com.showtime.payment.api.PaymentDtos.PaymentResponse;
import com.showtime.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** Internal: booking-service opens a payment intent. Not routed by the gateway. */
    @PostMapping("/internal/payments")
    public PaymentResponse create(@Valid @RequestBody CreatePaymentRequest request) {
        return paymentService.create(request);
    }

    @GetMapping("/api/payments/{id}")
    public PaymentResponse get(@PathVariable UUID id, Authentication auth) {
        return paymentService.get(id, userId(auth), isAdmin(auth));
    }

    /** The MockPay checkout page posts the user's choice here. */
    @PostMapping("/api/payments/{id}/mockpay")
    public PaymentResponse mockPay(@PathVariable UUID id, @Valid @RequestBody MockPayRequest request, Authentication auth) {
        return paymentService.mockPay(id, request.outcome(), userId(auth));
    }

    private static String userId(Authentication auth) {
        return ((Jwt) auth.getPrincipal()).getSubject();
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
