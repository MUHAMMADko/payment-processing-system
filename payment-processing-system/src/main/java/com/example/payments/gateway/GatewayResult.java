package com.example.payments.gateway;

public class GatewayResult {

    private final GatewayOutcome outcome;
    private final String providerPaymentId;
    private final String message;

    private GatewayResult(GatewayOutcome outcome, String providerPaymentId, String message) {
        this.outcome = outcome;
        this.providerPaymentId = providerPaymentId;
        this.message = message;
    }

    public static GatewayResult success(String providerPaymentId) {
        return new GatewayResult(GatewayOutcome.SUCCESS, providerPaymentId, "gateway approved");
    }

    public static GatewayResult failure(String providerPaymentId, String message) {
        return new GatewayResult(GatewayOutcome.FAILURE, providerPaymentId, message);
    }

    public static GatewayResult timeout(String providerPaymentId) {
        return new GatewayResult(GatewayOutcome.TIMEOUT, providerPaymentId, "gateway timeout");
    }

    public static GatewayResult asyncPending(String providerPaymentId) {
        return new GatewayResult(GatewayOutcome.ASYNC_PENDING, providerPaymentId, "gateway will callback asynchronously");
    }

    public GatewayOutcome getOutcome() {
        return outcome;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public String getMessage() {
        return message;
    }
}
