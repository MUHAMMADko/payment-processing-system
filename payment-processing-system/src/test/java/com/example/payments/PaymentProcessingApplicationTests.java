package com.example.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.payments.api.dto.CreatePaymentRequest;
import com.example.payments.api.dto.WebhookRequest;
import com.example.payments.domain.Payment;
import com.example.payments.domain.PaymentStatus;
import com.example.payments.gateway.GatewayResult;
import com.example.payments.gateway.PaymentGatewayClient;
import com.example.payments.repository.PaymentRepository;
import com.example.payments.repository.WebhookEventRepository;
import com.example.payments.service.PaymentService;
import com.example.payments.service.WebhookResult;
import com.example.payments.service.WebhookService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentProcessingApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private WebhookEventRepository webhookEventRepository;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private WebhookService webhookService;

    @MockBean
    private PaymentGatewayClient gatewayClient;

    @BeforeEach
    void setUp() {
        webhookEventRepository.deleteAll();
        paymentRepository.deleteAll();
        Mockito.reset(gatewayClient);
        when(gatewayClient.charge(any(Payment.class))).thenReturn(GatewayResult.success("gw_test"));
    }

    @Test
    void idempotentRequestReturnsSamePayment() throws Exception {
        String body = "{\"merchantReference\":\"order-1\",\"amount\":42.50,\"currency\":\"USD\"}";

        MvcResult first = mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andReturn();

        MvcResult second = mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andReturn();

        JsonNode firstJson = objectMapper.readTree(first.getResponse().getContentAsString());
        JsonNode secondJson = objectMapper.readTree(second.getResponse().getContentAsString());
        assertThat(secondJson.get("id").asText()).isEqualTo(firstJson.get("id").asText());
        assertThat(paymentRepository.count()).isEqualTo(1);
    }

    @Test
    void invalidPaymentIsRejected() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header("Idempotency-Key", "bad-input")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"merchantReference\":\"order-2\",\"amount\":0,\"currency\":\"US\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("validation failed"));
    }

    @Test
    void statusEndpointReturnsPayment() throws Exception {
        Payment payment = createPayment("idem-status", "order-status");

        mockMvc.perform(get("/api/payments/{id}", payment.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(payment.getId()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void retriesStopAfterConfiguredAttempts() {
        when(gatewayClient.charge(any(Payment.class)))
                .thenReturn(GatewayResult.timeout("gw_retry"))
                .thenReturn(GatewayResult.timeout("gw_retry"));

        Payment payment = createPayment("idem-retry", "order-retry");
        paymentService.process(payment.getId());

        Payment afterFirstAttempt = paymentRepository.findById(payment.getId()).orElseThrow(AssertionError::new);
        assertThat(afterFirstAttempt.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(afterFirstAttempt.getAttempts()).isEqualTo(1);

        afterFirstAttempt.setNextAttemptAt(Instant.now().minusMillis(1));
        paymentRepository.saveAndFlush(afterFirstAttempt);
        paymentService.process(payment.getId());

        Payment failed = paymentRepository.findById(payment.getId()).orElseThrow(AssertionError::new);
        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(failed.getAttempts()).isEqualTo(2);
    }

    @Test
    void duplicateWebhookIsIgnored() {
        Payment payment = createPayment("idem-webhook", "order-webhook");
        when(gatewayClient.charge(any(Payment.class))).thenReturn(GatewayResult.asyncPending("gw_webhook"));
        paymentService.process(payment.getId());

        WebhookRequest request = webhook("evt-1", "gw_webhook", "SUCCESS");
        assertThat(webhookService.handle(request)).isEqualTo(WebhookResult.APPLIED);
        assertThat(webhookService.handle(request)).isEqualTo(WebhookResult.DUPLICATE_IGNORED);

        Payment updated = paymentRepository.findById(payment.getId()).orElseThrow(AssertionError::new);
        assertThat(updated.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void conflictingTerminalWebhookDoesNotOverwriteSuccess() {
        Payment payment = createPayment("idem-conflict", "order-conflict");
        when(gatewayClient.charge(any(Payment.class))).thenReturn(GatewayResult.success("gw_conflict"));
        paymentService.process(payment.getId());

        WebhookResult result = webhookService.handle(webhook("evt-conflict", "gw_conflict", "FAILED"));

        Payment updated = paymentRepository.findById(payment.getId()).orElseThrow(AssertionError::new);
        assertThat(result).isEqualTo(WebhookResult.CONFLICT_IGNORED);
        assertThat(updated.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void earlyWebhookIsStoredAndReplayedAfterProviderIdIsKnown() {
        WebhookResult early = webhookService.handle(webhook("evt-early", "gw_early", "SUCCESS"));
        assertThat(early).isEqualTo(WebhookResult.ACCEPTED_UNMATCHED);

        Payment payment = createPayment("idem-early", "order-early");
        when(gatewayClient.charge(any(Payment.class))).thenReturn(GatewayResult.asyncPending("gw_early"));
        paymentService.process(payment.getId());

        Payment updated = paymentRepository.findById(payment.getId()).orElseThrow(AssertionError::new);
        assertThat(updated.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    private Payment createPayment(String idempotencyKey, String merchantReference) {
        CreatePaymentRequest request = new CreatePaymentRequest();
        request.setMerchantReference(merchantReference);
        request.setAmount(new BigDecimal("10.00"));
        request.setCurrency("USD");
        return paymentService.create(idempotencyKey, request);
    }

    private WebhookRequest webhook(String eventId, String providerPaymentId, String status) {
        WebhookRequest request = new WebhookRequest();
        request.setEventId(eventId);
        request.setProviderPaymentId(providerPaymentId);
        request.setStatus(status);
        return request;
    }
}
