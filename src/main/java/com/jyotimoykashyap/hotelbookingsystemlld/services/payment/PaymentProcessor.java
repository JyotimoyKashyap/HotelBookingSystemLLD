package com.jyotimoykashyap.hotelbookingsystemlld.services.payment;

import com.jyotimoykashyap.hotelbookingsystemlld.entities.PaymentStatus;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Strategy interface for handling a specific payment method (e.g. CARD, UPI, WALLET).
 */
public interface PaymentProcessor {

    String methodName();

    PaymentResult process(BigDecimal amount, Map<String, Object> details);

    record PaymentResult(
            PaymentStatus status,
            String gatewayReference
    ) {
    }
}
