package com.example.payments.gateway;

import com.example.payments.domain.Payment;

public interface PaymentGatewayClient {

    GatewayResult charge(Payment payment);
}
