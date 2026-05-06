package com.example.payments.api.dto;

public class WebhookResponse {

    private final String result;

    public WebhookResponse(String result) {
        this.result = result;
    }

    public String getResult() {
        return result;
    }
}
