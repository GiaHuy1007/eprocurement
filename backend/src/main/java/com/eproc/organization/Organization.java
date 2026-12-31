package com.eproc.organization;

import com.eproc.security.OrganizationStatus;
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

import java.time.Instant;

@Entity
@Table(name = "organizations")
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "tax_code", nullable = false, unique = true, length = 50)
    private String taxCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private OrganizationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OrganizationStatus status = OrganizationStatus.PENDING;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "contact_person", length = 150)
    private String contactPerson;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "categories", columnDefinition = "text")
    private String categories;

    @Column(name = "products_services", columnDefinition = "text")
    private String productsServices;

    @Column(name = "capabilities", columnDefinition = "text")
    private String capabilities;

    @Column(name = "rejection_reason", columnDefinition = "text")
    private String rejectionReason;

    @Column(name = "is_demo_data", nullable = false)
    private boolean isDemoData;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Organization() {
    }

    public Organization(String name, String taxCode, OrganizationType type, OrganizationStatus status,
                        String address, String contactPerson, String email, String phone,
                        String categories, String productsServices, String capabilities) {
        this.name = name;
        this.taxCode = taxCode;
        this.type = type;
        this.status = status;
        this.address = address;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
        this.categories = categories;
        this.productsServices = productsServices;
        this.capabilities = capabilities;
        this.isDemoData = false;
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

    public void approve() {
        this.status = OrganizationStatus.APPROVED;
        this.rejectionReason = null;
    }

    public void reject(String reason) {
        this.status = OrganizationStatus.REJECTED;
        this.rejectionReason = reason;
    }

    public void suspend(String reason) {
        this.status = OrganizationStatus.SUSPENDED;
        if (reason != null && !reason.isBlank()) {
            this.rejectionReason = reason;
        }
    }

    public void updateSupplierProfile(String address, String contactPerson, String phone,
                                      String categories, String productsServices, String capabilities) {
        this.address = address;
        this.contactPerson = contactPerson;
        this.phone = phone;
        this.categories = categories;
        this.productsServices = productsServices;
        this.capabilities = capabilities;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getTaxCode() {
        return taxCode;
    }

    public OrganizationType getType() {
        return type;
    }

    public OrganizationStatus getStatus() {
        return status;
    }

    public String getAddress() {
        return address;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getCategories() {
        return categories;
    }

    public String getProductsServices() {
        return productsServices;
    }

    public String getCapabilities() {
        return capabilities;
    }

    public String getRejectionReason() {
        return rejectionReason;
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
