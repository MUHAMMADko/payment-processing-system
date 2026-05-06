package com.example.payments.api.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;

public class WebhookRequest {

    @NotBlank
    private String eventId;

    @NotBlank
    private String providerPaymentId;

    @NotBlank
    @Pattern(regexp = "SUCCESS|FAILED", message = "status must be SUCCESS or FAILED")
    private String status;

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public void setProviderPaymentId(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
