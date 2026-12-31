package com.eproc.quotation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "quotations")
public class Quotation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rfq_id", nullable = false)
    private Long rfqId;

    @Column(name = "supplier_org_id", nullable = false)
    private Long supplierOrgId;

    @Column(name = "submitted_by", nullable = false)
    private Long submittedBy;

    @Column(name = "unit_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "total_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalPrice;

    @Column(name = "delivery_days", nullable = false)
    private int deliveryDays;

    @Column(name = "payment_terms", nullable = false, length = 255)
    private String paymentTerms;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @Column(name = "notes", columnDefinition = "text")
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private QuotationStatus status = QuotationStatus.SUBMITTED;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Quotation() {
    }

    public Quotation(Long rfqId, Long supplierOrgId, Long submittedBy, BigDecimal unitPrice,
                     int quantity, BigDecimal totalPrice, int deliveryDays, String paymentTerms,
                     LocalDate validUntil, String notes) {
        this.rfqId = rfqId;
        this.supplierOrgId = supplierOrgId;
        this.submittedBy = submittedBy;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.totalPrice = totalPrice;
        this.deliveryDays = deliveryDays;
        this.paymentTerms = paymentTerms;
        this.validUntil = validUntil;
        this.notes = notes;
        this.status = QuotationStatus.SUBMITTED;
    }

    public void updateSubmission(Long submittedBy, BigDecimal unitPrice, int quantity,
                                 BigDecimal totalPrice, int deliveryDays, String paymentTerms,
                                 LocalDate validUntil, String notes) {
        this.submittedBy = submittedBy;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.totalPrice = totalPrice;
        this.deliveryDays = deliveryDays;
        this.paymentTerms = paymentTerms;
        this.validUntil = validUntil;
        this.notes = notes;
    }

    public void updateStatus(QuotationStatus status) {
        this.status = status;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (this.submittedAt == null) {
            this.submittedAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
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

    public Long getSubmittedBy() {
        return submittedBy;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    public int getDeliveryDays() {
        return deliveryDays;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public String getNotes() {
        return notes;
    }

    public QuotationStatus getStatus() {
        return status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
