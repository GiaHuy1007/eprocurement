package com.eproc.rfq;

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
@Table(name = "rfq_invitations")
public class RfqInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rfq_id", nullable = false)
    private Long rfqId;

    @Column(name = "supplier_org_id", nullable = false)
    private Long supplierOrgId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RfqInvitationStatus status = RfqInvitationStatus.INVITED;

    @Column(name = "invited_at", nullable = false, updatable = false)
    private Instant invitedAt;

    @Column(name = "viewed_at")
    private Instant viewedAt;

    protected RfqInvitation() {
    }

    public RfqInvitation(Long rfqId, Long supplierOrgId) {
        this.rfqId = rfqId;
        this.supplierOrgId = supplierOrgId;
        this.status = RfqInvitationStatus.INVITED;
    }

    public boolean markViewed() {
        if (this.status == RfqInvitationStatus.INVITED) {
            this.status = RfqInvitationStatus.VIEWED;
            this.viewedAt = Instant.now();
            return true;
        }
        return false;
    }

    public void markQuoted() {
        if (this.viewedAt == null) {
            this.viewedAt = Instant.now();
        }
        this.status = RfqInvitationStatus.QUOTED;
    }

    @PrePersist
    void prePersist() {
        if (this.invitedAt == null) {
            this.invitedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getRfqId() {
        return rfqId;
    }

    public Long getSupplierOrgId() {
        return supplierOrgId;
    }

    public RfqInvitationStatus getStatus() {
        return status;
    }

    public Instant getInvitedAt() {
        return invitedAt;
    }

    public Instant getViewedAt() {
        return viewedAt;
    }
}
