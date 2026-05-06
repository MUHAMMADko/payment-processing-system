package com.example.payments.gateway;

import com.example.payments.api.dto.WebhookRequest;
import com.example.payments.config.PaymentProperties;
import com.example.payments.service.WebhookService;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class GatewayCallbackEmitter {

    private final PaymentProperties properties;
    private final WebhookService webhookService;

    public GatewayCallbackEmitter(PaymentProperties properties, WebhookService webhookService) {
        this.properties = properties;
        this.webhookService = webhookService;
    }

    @Async
    public void emit(String providerId) {
        sleepRandomDelay();
        WebhookRequest request = new WebhookRequest();
        request.setEventId("evt_" + UUID.randomUUID());
        request.setProviderPaymentId(providerId);
        request.setStatus(ThreadLocalRandom.current().nextBoolean() ? "SUCCESS" : "FAILED");
        webhookService.handle(request);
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
}
