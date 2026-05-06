package com.example.payments.repository;

import com.example.payments.domain.WebhookEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookEventRepository extends JpaRepository<WebhookEvent, String> {

    List<WebhookEvent> findByProviderPaymentId(String providerPaymentId);
}
