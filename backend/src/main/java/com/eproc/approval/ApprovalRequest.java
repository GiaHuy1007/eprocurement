package com.eproc.approval;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "approval_requests")
public class ApprovalRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rfq_id", nullable = false)
    private Long rfqId;

    @Column(name = "quotation_id", nullable = false)
    private Long quotationId;

    @Column(name = "requested_by", nullable = false)
    private Long requestedBy;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "ai_summary_snapshot", columnDefinition = "text")
    private String aiSummarySnapshot;

    @Column(name = "justification", columnDefinition = "text")
    private String justification;

    @Column(name = "decision_note", columnDefinition = "text")
    private String decisionNote;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ApprovalRequest() {
    }

    public ApprovalRequest(Long rfqId, Long quotationId, Long requestedBy,
                           String aiSummarySnapshot, String justification) {
        this.rfqId = rfqId;
        this.quotationId = quotationId;
        this.requestedBy = requestedBy;
        this.aiSummarySnapshot = aiSummarySnapshot;
        this.justification = justification;
        this.status = ApprovalStatus.PENDING;
    }

    public void approve(Long approverId, String decisionNote) {
        this.approverId = approverId;
        this.decisionNote = decisionNote;
        this.status = ApprovalStatus.APPROVED;
        this.decidedAt = Instant.now();
    }

    public void reject(Long approverId, String decisionNote) {
        this.approverId = approverId;
        this.decisionNote = decisionNote;
        this.status = ApprovalStatus.REJECTED;
        this.decidedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getRfqId() {
        return rfqId;
    }

    public Long getQuotationId() {
        return quotationId;
    }

    public Long getRequestedBy() {
        return requestedBy;
    }

    public Long getApproverId() {
        return approverId;
    }

    public String getAiSummarySnapshot() {
        return aiSummarySnapshot;
    }

    public String getJustification() {
        return justification;
    }

    public String getDecisionNote() {
        return decisionNote;
    }

    public ApprovalStatus getStatus() {
        return status;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
