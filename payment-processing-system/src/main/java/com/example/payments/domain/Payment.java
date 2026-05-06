package com.example.payments.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import javax.persistence.Version;
import org.hibernate.annotations.GenericGenerator;

@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_payment_idempotency", columnNames = "idempotency_key")
        })
public class Payment {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    private String id;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 120)
    private String idempotencyKey;

    @Column(name = "merchant_reference", nullable = false, updatable = false, length = 120)
    private String merchantReference;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "provider_payment_id", unique = true)
    private String providerPaymentId;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private long version;

    protected Payment() {
    }

    public Payment(String idempotencyKey, String merchantReference, BigDecimal amount, String currency) {
        this.idempotencyKey = idempotencyKey;
        this.merchantReference = merchantReference;
        this.amount = amount;
        this.currency = currency;
        this.nextAttemptAt = Instant.now();
    }

    public boolean transitionTo(PaymentStatus next, String reason) {
        if (status.isTerminal()) {
            return false;
        }
        if (status == next) {
            return false;
        }
        if (status == PaymentStatus.PENDING && (next == PaymentStatus.PROCESSING || next == PaymentStatus.FAILED)) {
            setStatus(next, reason);
            return true;
        }
        if (status == PaymentStatus.PROCESSING && (next == PaymentStatus.SUCCESS || next == PaymentStatus.FAILED || next == PaymentStatus.PENDING)) {
            setStatus(next, reason);
            return true;
        }
        return false;
    }

    private void setStatus(PaymentStatus next, String reason) {
        this.status = next;
        this.lastError = reason;
        this.updatedAt = Instant.now();
    }

    public void incrementAttempts() {
        attempts++;
        updatedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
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

    public void setProviderPaymentId(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void setNextAttemptAt(Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
        this.updatedAt = Instant.now();
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Payment)) {
            return false;
        }
        Payment payment = (Payment) o;
        return Objects.equals(id, payment.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
