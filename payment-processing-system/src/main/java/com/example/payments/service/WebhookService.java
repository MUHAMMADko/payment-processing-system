package com.example.payments.service;

import com.example.payments.api.dto.WebhookRequest;
import com.example.payments.domain.Payment;
import com.example.payments.domain.PaymentStatus;
import com.example.payments.domain.WebhookEvent;
import com.example.payments.repository.PaymentRepository;
import com.example.payments.repository.WebhookEventRepository;
import java.util.List;
import javax.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final WebhookEventRepository webhookEventRepository;
    private final PaymentRepository paymentRepository;

    public WebhookService(WebhookEventRepository webhookEventRepository, PaymentRepository paymentRepository) {
        this.webhookEventRepository = webhookEventRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public WebhookResult handle(WebhookRequest request) {
        WebhookResult stored = storeEvent(request);
        if (stored == WebhookResult.DUPLICATE_IGNORED) {
            return stored;
        }
        return applyEvent(request.getProviderPaymentId(), PaymentStatus.valueOf(request.getStatus()));
    }

    @Transactional
    public void replayStoredEvents(String providerPaymentId) {
        List<WebhookEvent> events = webhookEventRepository.findByProviderPaymentId(providerPaymentId);
        for (WebhookEvent event : events) {
            applyEvent(event.getProviderPaymentId(), PaymentStatus.valueOf(event.getStatus()));
        }
    }

    private WebhookResult storeEvent(WebhookRequest request) {
        if (webhookEventRepository.existsById(request.getEventId())) {
            log.info("duplicate webhook ignored eventId={}", request.getEventId());
            return WebhookResult.DUPLICATE_IGNORED;
        }
        try {
            webhookEventRepository.saveAndFlush(new WebhookEvent(
                    request.getEventId(),
                    request.getProviderPaymentId(),
                    request.getStatus()));
            log.info("webhook received eventId={} providerId={} status={}",
                    request.getEventId(), request.getProviderPaymentId(), request.getStatus());
            return WebhookResult.APPLIED;
        } catch (DataIntegrityViolationException e) {
            log.info("duplicate webhook ignored eventId={}", request.getEventId());
            return WebhookResult.DUPLICATE_IGNORED;
        }
    }

    private WebhookResult applyEvent(String providerPaymentId, PaymentStatus callbackStatus) {
        Payment payment = paymentRepository.findByProviderPaymentId(providerPaymentId).orElse(null);
        if (payment == null) {
            log.info("webhook accepted before payment was matched providerId={}", providerPaymentId);
            return WebhookResult.ACCEPTED_UNMATCHED;
        }
        PaymentStatus before = payment.getStatus();
        boolean changed = payment.transitionTo(callbackStatus, "gateway callback " + callbackStatus);
        if (!changed && before.isTerminal() && before != callbackStatus) {
            log.warn("conflicting terminal webhook ignored paymentId={} current={} callback={}",
                    payment.getId(), before, callbackStatus);
            return WebhookResult.CONFLICT_IGNORED;
        }
        if (changed) {
            payment.setNextAttemptAt(null);
            paymentRepository.save(payment);
            log.info("webhook applied paymentId={} status={}", payment.getId(), callbackStatus);
        }
        return WebhookResult.APPLIED;
    }
}
