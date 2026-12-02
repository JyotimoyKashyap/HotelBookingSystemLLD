package com.jyotimoykashyap.hotelbookingsystemlld.services.payment;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class UpiPaymentProcessor extends AbstractPaymentProcessor {

    public UpiPaymentProcessor(PaymentGateway paymentGateway) {
        super(paymentGateway);
    }

    @Override
    public String methodName() {
        return "UPI";
    }

    @Override
    protected void validateDetails(Map<String, Object> details) {
        String upiId = requireDetail(details, "upiId");
        if (!upiId.contains("@")) {
            throw new IllegalArgumentException("Invalid upiId format");
        }
    }
}
