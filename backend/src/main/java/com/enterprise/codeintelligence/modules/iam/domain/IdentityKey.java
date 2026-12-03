package com.enterprise.codeintelligence.modules.iam.domain;

public record IdentityKey(String issuer, String subject) {
    public IdentityKey {
        if (issuer == null || issuer.isBlank() || subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Issuer and subject are required");
        }
    }
}
