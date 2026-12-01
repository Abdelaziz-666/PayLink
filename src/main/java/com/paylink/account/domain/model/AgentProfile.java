package com.paylink.account.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class AgentProfile {

    private final UUID agentId;
    private final String terminalCode;
    private boolean active;
    private final Instant registeredAt;

    public AgentProfile(UUID agentId, String terminalCode, boolean active, Instant registeredAt) {
        this.agentId = Objects.requireNonNull(agentId, "agentId cannot be null");
        if (terminalCode == null || terminalCode.isBlank()) {
            throw new IllegalArgumentException("terminalCode cannot be blank");
        }
        this.terminalCode = terminalCode.trim();
        this.active = active;
        this.registeredAt = Objects.requireNonNull(registeredAt, "registeredAt cannot be null");
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public String getTerminalCode() {
        return terminalCode;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getRegisteredAt() {
        return registeredAt;
    }
}