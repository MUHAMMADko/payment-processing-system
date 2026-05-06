package com.example.payments.api.dto;

import com.example.payments.domain.Payment;
import com.example.payments.domain.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;

public class PaymentResponse {

    private final String id;
    private final String merchantReference;
    private final BigDecimal amount;
    private final String currency;
    private final PaymentStatus status;
    private final String providerPaymentId;
    private final int attempts;
    private final String lastError;
    private final Instant nextAttemptAt;
    private final Instant createdAt;
    private final Instant updatedAt;

    public PaymentResponse(Payment payment) {
        this.id = payment.getId();
        this.merchantReference = payment.getMerchantReference();
        this.amount = payment.getAmount();
        this.currency = payment.getCurrency();
        this.status = payment.getStatus();
        this.providerPaymentId = payment.getProviderPaymentId();
        this.attempts = payment.getAttempts();
        this.lastError = payment.getLastError();
        this.nextAttemptAt = payment.getNextAttemptAt();
        this.createdAt = payment.getCreatedAt();
        this.updatedAt = payment.getUpdatedAt();
    }

    public String getId() {
        return id;
    }

    public String getMerchantReference() {
        return merchantReference;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
