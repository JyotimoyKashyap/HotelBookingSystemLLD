package com.jyotimoykashyap.hotelbookingsystemlld.services.payment;

import com.jyotimoykashyap.hotelbookingsystemlld.entities.PaymentStatus;
import com.jyotimoykashyap.hotelbookingsystemlld.services.payment.PaymentProcessor.PaymentResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentProcessorsTest {

    private final PaymentGateway gateway = new MockPaymentGateway();

    @Test
    void cardProcessorValidatesCardTokenAndChargesGateway() {
        CardPaymentProcessor processor = new CardPaymentProcessor(gateway);

        PaymentResult result = processor.process(new BigDecimal("16500.00"), Map.of("cardToken", "tok_visa_4242"));
        assertThat(result.status()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(result.gatewayReference()).startsWith("mock_txn_");

        assertThatThrownBy(() -> processor.process(new BigDecimal("16500.00"), Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cardToken");
    }

    @Test
    void upiProcessorValidatesUpiIdFormat() {
        UpiPaymentProcessor processor = new UpiPaymentProcessor(gateway);

        PaymentResult result = processor.process(new BigDecimal("16500.00"), Map.of("upiId", "aarav@okaxis"));
        assertThat(result.status()).isEqualTo(PaymentStatus.SUCCESS);

        assertThatThrownBy(() -> processor.process(new BigDecimal("16500.00"), Map.of("upiId", "invalid-upi")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("upiId");
    }

    @Test
    void walletProcessorValidatesProviderAndAccountIdAndSupportsSimulatedFailure() {
        WalletPaymentProcessor processor = new WalletPaymentProcessor(gateway);

        PaymentResult failed = processor.process(
                new BigDecimal("16500.00"),
                Map.of("walletProvider", "PAYTM", "walletAccountId", "w_123", "simulateFailure", true)
        );
        assertThat(failed.status()).isEqualTo(PaymentStatus.FAILED);

        assertThatThrownBy(() -> processor.process(
                new BigDecimal("16500.00"),
                Map.of("walletProvider", "PAYTM")
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("walletAccountId");
    }
}
