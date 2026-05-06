package com.example.payments.api;

import com.example.payments.api.dto.WebhookRequest;
import com.example.payments.api.dto.WebhookResponse;
import com.example.payments.service.WebhookResult;
import com.example.payments.service.WebhookService;
import javax.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/webhooks/gateway")
public class WebhookController {

    private final WebhookService webhookService;

    public WebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @PostMapping
    public ResponseEntity<WebhookResponse> handle(@Valid @RequestBody WebhookRequest request) {
        WebhookResult result = webhookService.handle(request);
        return ResponseEntity.accepted().body(new WebhookResponse(result.name()));
    }
}
