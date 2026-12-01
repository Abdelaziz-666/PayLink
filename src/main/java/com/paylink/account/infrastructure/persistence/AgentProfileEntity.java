package com.paylink.account.infrastructure.persistence;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "agent_profiles")
public class AgentProfileEntity {

    @Id
    @Column(name = "agent_id", nullable = false, updatable = false)
    private UUID agentId;

    @Column(name = "terminal_code", nullable = false, unique = true, length = 50)
    private String terminalCode;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "registered_at", nullable = false, updatable = false)
    private Instant registeredAt;

    protected AgentProfileEntity() {
    }

    public AgentProfileEntity(UUID agentId, String terminalCode, boolean active, Instant registeredAt) {
        this.agentId = agentId;
        this.terminalCode = terminalCode;
        this.active = active;
        this.registeredAt = registeredAt;
    }

    public UUID getAgentId() { return agentId; }
    public String getTerminalCode() { return terminalCode; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getRegisteredAt() { return registeredAt; }
}
