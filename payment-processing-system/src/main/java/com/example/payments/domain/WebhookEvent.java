package com.example.payments.domain;

import java.time.Instant;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

@Entity
@Table(name = "webhook_events")
public class WebhookEvent {

    @Id
    @Column(name = "event_id", length = 120)
    private String eventId;

    @Column(name = "provider_payment_id", nullable = false, length = 120)
    private String providerPaymentId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt = Instant.now();

    protected WebhookEvent() {
    }

    public WebhookEvent(String eventId, String providerPaymentId, String status) {
        this.eventId = eventId;
        this.providerPaymentId = providerPaymentId;
        this.status = status;
    }

    public String getEventId() {
        return eventId;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public String getStatus() {
        return status;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }
}
