package com.eproc.organization;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "supplier_reviews")
public class SupplierReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "po_id", nullable = false, unique = true)
    private Long poId;

    @Column(name = "buyer_org_id", nullable = false)
    private Long buyerOrgId;

    @Column(name = "supplier_org_id", nullable = false)
    private Long supplierOrgId;

    @Column(name = "rating", nullable = false)
    private short rating;

    @Column(name = "comment", columnDefinition = "text")
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SupplierReview() {
    }

    public SupplierReview(Long poId, Long buyerOrgId, Long supplierOrgId, short rating, String comment) {
        this.poId = poId;
        this.buyerOrgId = buyerOrgId;
        this.supplierOrgId = supplierOrgId;
        this.rating = rating;
        this.comment = comment;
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

    public Long getPoId() {
        return poId;
    }

    public Long getBuyerOrgId() {
        return buyerOrgId;
    }

    public Long getSupplierOrgId() {
        return supplierOrgId;
    }

    public short getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
