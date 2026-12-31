package com.eproc.rfq;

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
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "rfqs")
public class Rfq {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "buyer_org_id", nullable = false)
    private Long buyerOrgId;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "item_name", nullable = false, length = 255)
    private String itemName;

    @Column(name = "specifications", columnDefinition = "text")
    private String specifications;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "unit", nullable = false, length = 50)
    private String unit;

    @Column(name = "delivery_location", nullable = false, length = 500)
    private String deliveryLocation;

    @Column(name = "delivery_deadline")
    private LocalDate deliveryDeadline;

    @Column(name = "quotation_deadline", nullable = false)
    private Instant quotationDeadline;

    @Column(name = "terms", columnDefinition = "text")
    private String terms;

    @Column(name = "target_budget", precision = 18, scale = 2)
    private BigDecimal targetBudget;

    @Column(name = "show_budget_to_supplier", nullable = false)
    private boolean showBudgetToSupplier;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private RfqVisibility visibility = RfqVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RfqStatus status = RfqStatus.DRAFT;

    @Column(name = "is_demo_data", nullable = false)
    private boolean isDemoData;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Rfq() {
    }

    public Rfq(String code, Long buyerOrgId, Long createdBy, String title, String itemName,
               String specifications, int quantity, String unit, String deliveryLocation,
               LocalDate deliveryDeadline, Instant quotationDeadline, String terms,
               BigDecimal targetBudget, boolean showBudgetToSupplier) {
        this.code = code;
        this.buyerOrgId = buyerOrgId;
        this.createdBy = createdBy;
        this.title = title;
        this.itemName = itemName;
        this.specifications = specifications;
        this.quantity = quantity;
        this.unit = unit;
        this.deliveryLocation = deliveryLocation;
        this.deliveryDeadline = deliveryDeadline;
        this.quotationDeadline = quotationDeadline;
        this.terms = terms;
        this.targetBudget = targetBudget;
        this.showBudgetToSupplier = showBudgetToSupplier;
        this.visibility = RfqVisibility.PRIVATE;
        this.status = RfqStatus.DRAFT;
        this.isDemoData = false;
    }

    public void updateDraft(String title, String itemName, String specifications, int quantity,
                            String unit, String deliveryLocation, LocalDate deliveryDeadline,
                            Instant quotationDeadline, String terms, BigDecimal targetBudget,
                            boolean showBudgetToSupplier) {
        this.title = title;
        this.itemName = itemName;
        this.specifications = specifications;
        this.quantity = quantity;
        this.unit = unit;
        this.deliveryLocation = deliveryLocation;
        this.deliveryDeadline = deliveryDeadline;
        this.quotationDeadline = quotationDeadline;
        this.terms = terms;
        this.targetBudget = targetBudget;
        this.showBudgetToSupplier = showBudgetToSupplier;
    }

    public void publish() {
        this.status = RfqStatus.OPEN;
    }

    public void markPendingApproval() {
        this.status = RfqStatus.PENDING_APPROVAL;
    }

    public void markEvaluating() {
        this.status = RfqStatus.EVALUATING;
    }

    public void markApproved() {
        this.status = RfqStatus.APPROVED;
    }

    public void markPoIssued() {
        this.status = RfqStatus.PO_ISSUED;
    }

    public void cancel() {
        this.status = RfqStatus.CANCELLED;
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

    public String getCode() {
        return code;
    }

    public Long getBuyerOrgId() {
        return buyerOrgId;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public String getTitle() {
        return title;
    }

    public String getItemName() {
        return itemName;
    }

    public String getSpecifications() {
        return specifications;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getUnit() {
        return unit;
    }

    public String getDeliveryLocation() {
        return deliveryLocation;
    }

    public LocalDate getDeliveryDeadline() {
        return deliveryDeadline;
    }

    public Instant getQuotationDeadline() {
        return quotationDeadline;
    }

    public String getTerms() {
        return terms;
    }

    public BigDecimal getTargetBudget() {
        return targetBudget;
    }

    public boolean isShowBudgetToSupplier() {
        return showBudgetToSupplier;
    }

    public RfqVisibility getVisibility() {
        return visibility;
    }

    public RfqStatus getStatus() {
        return status;
    }

    public boolean isDemoData() {
        return isDemoData;
    }

    public int getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
