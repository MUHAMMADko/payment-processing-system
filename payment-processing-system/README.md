# Payment Processing System

Spring Boot implementation of a payment processing backend assignment. It models a real payment gateway flow with idempotent initiation, controlled state transitions, retry with exponential backoff, simulated provider failures/timeouts, webhook handling, optimistic locking, and focused tests.

## Tech

- Java 8 compatible
- Spring Boot 2.7
- Spring Web, Validation, JPA, H2
- Resilience4j circuit breaker
- Springdoc OpenAPI UI

## Run

```bash
mvn spring-boot:run
```

API docs:

```text
http://localhost:8080/swagger-ui/index.html
```

H2 console:

```text
http://localhost:8080/h2-console
JDBC URL: jdbc:h2:mem:payments
```

## API

Create payment:

```bash
curl -X POST http://localhost:8080/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: order-123" \
  -d '{"merchantReference":"order-123","amount":120.50,"currency":"USD"}'
```

Get payment:

```bash
curl http://localhost:8080/api/payments/{paymentId}
```

Simulate provider webhook:

```bash
curl -X POST http://localhost:8080/api/webhooks/gateway \
  -H "Content-Type: application/json" \
  -d '{"providerPaymentId":"gw_abc","status":"SUCCESS","eventId":"evt_1"}'
```

## Design Notes

- `Idempotency-Key` has a unique database constraint, so duplicate client retries return the original payment.
- `Payment.status` is constrained to legal transitions. Terminal states (`SUCCESS`, `FAILED`) cannot be overwritten by conflicting callbacks.
- `@Version` optimistic locking prevents lost updates if parallel workers or webhooks touch the same row.
- A short-lived in-memory keyed lock prevents duplicate processing inside one service instance. The database version remains the correctness layer.
- Retry attempts are capped by configuration and scheduled with exponential backoff.
- Gateway simulation can return success, failure, timeout, or delayed asynchronous callback.
- Webhooks are deduplicated by `eventId` and can safely arrive before, during, or after processing.

## Useful Configuration

```yaml
payment:
  retry:
    max-attempts: 3
    initial-backoff-ms: 1000
    multiplier: 2
  gateway:
    min-delay-ms: 100
    max-delay-ms: 800
    timeout-probability: 0.15
    failure-probability: 0.25
    async-callback-probability: 0.35
```

## Tests

```bash
mvn test
```

Tests cover idempotent creation, invalid input, duplicate callbacks, conflicting terminal callbacks, and retry exhaustion.
