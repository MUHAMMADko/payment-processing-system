package com.example.payments.service;

public class PaymentNotFoundException extends RuntimeException {

    public PaymentNotFoundException(String id) {
        super("payment not found: " + id);
    }
}
