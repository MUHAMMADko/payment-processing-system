package com.example.payments.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

    private final Retry retry = new Retry();
    private final Gateway gateway = new Gateway();

    public Retry getRetry() {
        return retry;
    }

    public Gateway getGateway() {
        return gateway;
    }

    public static class Retry {
        private int maxAttempts = 3;
        private long initialBackoffMs = 1000;
        private double multiplier = 2.0;

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getInitialBackoffMs() {
            return initialBackoffMs;
        }

        public void setInitialBackoffMs(long initialBackoffMs) {
            this.initialBackoffMs = initialBackoffMs;
        }

        public double getMultiplier() {
            return multiplier;
        }

        public void setMultiplier(double multiplier) {
            this.multiplier = multiplier;
        }
    }

    public static class Gateway {
        private long minDelayMs = 100;
        private long maxDelayMs = 800;
        private double timeoutProbability = 0.15;
        private double failureProbability = 0.25;
        private double asyncCallbackProbability = 0.35;

        public long getMinDelayMs() {
            return minDelayMs;
        }

        public void setMinDelayMs(long minDelayMs) {
            this.minDelayMs = minDelayMs;
        }

        public long getMaxDelayMs() {
            return maxDelayMs;
        }

        public void setMaxDelayMs(long maxDelayMs) {
            this.maxDelayMs = maxDelayMs;
        }

        public double getTimeoutProbability() {
            return timeoutProbability;
        }

        public void setTimeoutProbability(double timeoutProbability) {
            this.timeoutProbability = timeoutProbability;
        }

        public double getFailureProbability() {
            return failureProbability;
        }

        public void setFailureProbability(double failureProbability) {
            this.failureProbability = failureProbability;
        }

        public double getAsyncCallbackProbability() {
            return asyncCallbackProbability;
        }

        public void setAsyncCallbackProbability(double asyncCallbackProbability) {
            this.asyncCallbackProbability = asyncCallbackProbability;
        }
    }
}
