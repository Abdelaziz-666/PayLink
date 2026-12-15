package com.paylink.billercatalog.infrastructure.persistence.entity;

import com.paylink.billercatalog.domain.enums.CatalogEnums.InquiryStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "bill_inquiries")
public class BillInquiryEntity {

    @Id
    @Column(name = "inquiry_id", nullable = false)
    private UUID inquiryId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "initiated_by_user_id", nullable = false)
    private UUID initiatedByUserId;

    @Column(name = "biller_account_ref", nullable = false, length = 100)
    private String billerAccountRef;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_payload", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> inputPayload;

    @Column(name = "biller_inquiry_ref", length = 120)
    private String billerInquiryRef;

    @Column(name = "due_amount_egp", precision = 14, scale = 2)
    private BigDecimal dueAmountEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private InquiryStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BillInquiryEntity() {}

    public BillInquiryEntity(UUID inquiryId, UUID serviceId, UUID initiatedByUserId,
                             String billerAccountRef, Map<String, String> inputPayload,
                             String billerInquiryRef, BigDecimal dueAmountEgp,
                             InquiryStatus status, Instant createdAt) {
        this.inquiryId = inquiryId;
        this.serviceId = serviceId;
        this.initiatedByUserId = initiatedByUserId;
        this.billerAccountRef = billerAccountRef;
        this.inputPayload = inputPayload;
        this.billerInquiryRef = billerInquiryRef;
        this.dueAmountEgp = dueAmountEgp;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getInquiryId() { return inquiryId; }
    public UUID getServiceId() { return serviceId; }
    public UUID getInitiatedByUserId() { return initiatedByUserId; }
    public String getBillerAccountRef() { return billerAccountRef; }
    public Map<String, String> getInputPayload() { return inputPayload; }
    public String getBillerInquiryRef() { return billerInquiryRef; }
    public BigDecimal getDueAmountEgp() { return dueAmountEgp; }
    public InquiryStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}