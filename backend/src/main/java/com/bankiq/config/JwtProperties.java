package com.bankiq.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bankiq.jwt")
public record JwtProperties(String secret, String issuer, String audience, Duration expiration) {

    @Override
    public String toString() {
        return "JwtProperties[secret=redacted]";
    }
}
