package com.eproc.po;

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
@Table(name = "purchase_orders")
public class PurchaseOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "po_number", nullable = false, unique = true, length = 50)
    private String poNumber;

    @Column(name = "rfq_id", nullable = false, unique = true)
    private Long rfqId;

    @Column(name = "quotation_id", nullable = false, unique = true)
    private Long quotationId;

    @Column(name = "buyer_org_id", nullable = false)
    private Long buyerOrgId;

    @Column(name = "supplier_org_id", nullable = false)
    private Long supplierOrgId;

    @Column(name = "issued_by", nullable = false)
    private Long issuedBy;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "delivery_location", nullable = false, length = 500)
    private String deliveryLocation;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    @Column(name = "payment_terms", length = 255)
    private String paymentTerms;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PoStatus status = PoStatus.ISSUED;

    @Column(name = "is_demo_data", nullable = false)
    private boolean isDemoData;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PurchaseOrder() {
    }

    public PurchaseOrder(String poNumber, Long rfqId, Long quotationId, Long buyerOrgId,
                         Long supplierOrgId, Long issuedBy, BigDecimal totalAmount,
                         String deliveryLocation, LocalDate expectedDeliveryDate,
                         String paymentTerms) {
        this.poNumber = poNumber;
        this.rfqId = rfqId;
        this.quotationId = quotationId;
        this.buyerOrgId = buyerOrgId;
        this.supplierOrgId = supplierOrgId;
        this.issuedBy = issuedBy;
        this.totalAmount = totalAmount;
        this.deliveryLocation = deliveryLocation;
        this.expectedDeliveryDate = expectedDeliveryDate;
        this.paymentTerms = paymentTerms;
        this.status = PoStatus.ISSUED;
        this.isDemoData = false;
    }

    public void updateStatus(PoStatus nextStatus) {
        this.status = nextStatus;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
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

    public String getPoNumber() {
        return poNumber;
    }

    public Long getRfqId() {
        return rfqId;
    }

    public Long getQuotationId() {
        return quotationId;
    }

    public Long getBuyerOrgId() {
        return buyerOrgId;
    }

    public Long getSupplierOrgId() {
        return supplierOrgId;
    }

    public Long getIssuedBy() {
        return issuedBy;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getDeliveryLocation() {
        return deliveryLocation;
    }

    public LocalDate getExpectedDeliveryDate() {
        return expectedDeliveryDate;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public PoStatus getStatus() {
        return status;
    }

    public boolean isDemoData() {
        return isDemoData;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
