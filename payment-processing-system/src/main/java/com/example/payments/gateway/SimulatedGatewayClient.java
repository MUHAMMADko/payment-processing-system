package com.example.payments.gateway;

import com.example.payments.config.PaymentProperties;
import com.example.payments.domain.Payment;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SimulatedGatewayClient implements PaymentGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(SimulatedGatewayClient.class);

    private final PaymentProperties properties;
    private final GatewayCallbackEmitter callbackEmitter;

    public SimulatedGatewayClient(PaymentProperties properties, GatewayCallbackEmitter callbackEmitter) {
        this.properties = properties;
        this.callbackEmitter = callbackEmitter;
    }

    @Override
    @CircuitBreaker(name = "gateway", fallbackMethod = "gatewayUnavailable")
    public GatewayResult charge(Payment payment) {
        sleepRandomDelay();
        String providerId = existingOrNewProviderId(payment);
        double roll = ThreadLocalRandom.current().nextDouble();
        double timeoutCutoff = properties.getGateway().getTimeoutProbability();
        double failureCutoff = timeoutCutoff + properties.getGateway().getFailureProbability();
        double asyncCutoff = failureCutoff + properties.getGateway().getAsyncCallbackProbability();

        if (roll < timeoutCutoff) {
            log.warn("gateway timeout paymentId={} providerId={}", payment.getId(), providerId);
            return GatewayResult.timeout(providerId);
        }
        if (roll < failureCutoff) {
            log.info("gateway declined paymentId={} providerId={}", payment.getId(), providerId);
            return GatewayResult.failure(providerId, "gateway declined payment");
        }
        if (roll < asyncCutoff) {
            callbackEmitter.emit(providerId);
            log.info("gateway accepted async paymentId={} providerId={}", payment.getId(), providerId);
            return GatewayResult.asyncPending(providerId);
        }

        log.info("gateway approved paymentId={} providerId={}", payment.getId(), providerId);
        return GatewayResult.success(providerId);
    }

    public GatewayResult gatewayUnavailable(Payment payment, Throwable throwable) {
        String providerId = existingOrNewProviderId(payment);
        log.warn("gateway circuit breaker fallback paymentId={} reason={}", payment.getId(), throwable.toString());
        return GatewayResult.timeout(providerId);
    }

    private void sleepRandomDelay() {
        long min = properties.getGateway().getMinDelayMs();
        long max = Math.max(min, properties.getGateway().getMaxDelayMs());
        long delay = max == min ? min : ThreadLocalRandom.current().nextLong(min, max + 1);
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String existingOrNewProviderId(Payment payment) {
        return payment.getProviderPaymentId() == null ? "gw_" + UUID.randomUUID() : payment.getProviderPaymentId();
    }
}
