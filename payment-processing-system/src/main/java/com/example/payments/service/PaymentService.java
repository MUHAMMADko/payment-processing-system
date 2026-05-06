package com.example.payments.service;

import com.example.payments.api.dto.CreatePaymentRequest;
import com.example.payments.config.PaymentProperties;
import com.example.payments.domain.Payment;
import com.example.payments.domain.PaymentStatus;
import com.example.payments.gateway.GatewayOutcome;
import com.example.payments.gateway.GatewayResult;
import com.example.payments.gateway.PaymentGatewayClient;
import com.example.payments.repository.PaymentRepository;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentGatewayClient gatewayClient;
    private final PaymentProperties properties;
    private final KeyedLockService keyedLockService;
    private final WebhookService webhookService;
    private final TransactionTemplate transactionTemplate;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentGatewayClient gatewayClient,
            PaymentProperties properties,
            KeyedLockService keyedLockService,
            WebhookService webhookService,
            TransactionTemplate transactionTemplate) {
        this.paymentRepository = paymentRepository;
        this.gatewayClient = gatewayClient;
        this.properties = properties;
        this.keyedLockService = keyedLockService;
        this.webhookService = webhookService;
        this.transactionTemplate = transactionTemplate;
    }

    public Payment create(String idempotencyKey, CreatePaymentRequest request) {
        return paymentRepository.findByIdempotencyKey(idempotencyKey)
                .orElseGet(() -> createNewPayment(idempotencyKey, request));
    }

    @Async
    public void processAsync(String paymentId) {
        process(paymentId);
    }

    public Payment get(String id) {
        return paymentRepository.findById(id).orElseThrow(() -> new PaymentNotFoundException(id));
    }

    @Scheduled(fixedDelay = 500)
    public void processDueRetries() {
        List<Payment> duePayments = paymentRepository.findDuePayments(
                Arrays.asList(PaymentStatus.PENDING),
                Instant.now());
        for (Payment payment : duePayments) {
            process(payment.getId());
        }
    }

    public void process(String paymentId) {
        boolean acquired = keyedLockService.tryWithLock(paymentId, () -> transactionTemplate.executeWithoutResult(status -> doProcess(paymentId)));
        if (!acquired) {
            log.info("payment already being processed paymentId={}", paymentId);
        }
    }

    protected void doProcess(String paymentId) {
        Payment payment = paymentRepository.findForUpdate(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
        if (payment.getStatus().isTerminal() || payment.getStatus() == PaymentStatus.PROCESSING) {
            return;
        }
        if (payment.getNextAttemptAt() != null && payment.getNextAttemptAt().isAfter(Instant.now())) {
            return;
        }

        payment.transitionTo(PaymentStatus.PROCESSING, null);
        payment.incrementAttempts();
        paymentRepository.saveAndFlush(payment);

        GatewayResult result = gatewayClient.charge(payment);
        payment.setProviderPaymentId(result.getProviderPaymentId());

        if (result.getOutcome() == GatewayOutcome.SUCCESS) {
            payment.transitionTo(PaymentStatus.SUCCESS, null);
            log.info("payment succeeded paymentId={} attempts={}", payment.getId(), payment.getAttempts());
        } else if (result.getOutcome() == GatewayOutcome.FAILURE) {
            failOrRetry(payment, result.getMessage());
        } else if (result.getOutcome() == GatewayOutcome.TIMEOUT) {
            failOrRetry(payment, result.getMessage());
        } else {
            payment.transitionTo(PaymentStatus.PENDING, result.getMessage());
            payment.setNextAttemptAt(nextAttempt(payment.getAttempts()));
            log.info("payment awaiting async callback paymentId={} providerId={}", payment.getId(), payment.getProviderPaymentId());
        }

        paymentRepository.saveAndFlush(payment);
        webhookService.replayStoredEvents(result.getProviderPaymentId());
    }

    private Payment createNewPayment(String idempotencyKey, CreatePaymentRequest request) {
        Payment payment = new Payment(
                idempotencyKey,
                request.getMerchantReference(),
                request.getAmount(),
                request.getCurrency());
        try {
            Payment saved = paymentRepository.saveAndFlush(payment);
            log.info("payment initiated paymentId={} merchantReference={}", saved.getId(), saved.getMerchantReference());
            return saved;
        } catch (DataIntegrityViolationException e) {
            return paymentRepository.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> e);
        }
    }

    private void failOrRetry(Payment payment, String reason) {
        if (payment.getAttempts() >= properties.getRetry().getMaxAttempts()) {
            payment.transitionTo(PaymentStatus.FAILED, reason);
            payment.setNextAttemptAt(null);
            log.warn("payment failed permanently paymentId={} attempts={} reason={}", payment.getId(), payment.getAttempts(), reason);
        } else {
            payment.transitionTo(PaymentStatus.PENDING, reason);
            payment.setNextAttemptAt(nextAttempt(payment.getAttempts()));
            log.info("payment scheduled for retry paymentId={} attempts={} nextAttemptAt={}",
                    payment.getId(), payment.getAttempts(), payment.getNextAttemptAt());
        }
    }

    private Instant nextAttempt(int attempts) {
        double multiplier = Math.pow(properties.getRetry().getMultiplier(), Math.max(0, attempts - 1));
        long delay = Math.round(properties.getRetry().getInitialBackoffMs() * multiplier);
        return Instant.now().plusMillis(delay);
    }
}
