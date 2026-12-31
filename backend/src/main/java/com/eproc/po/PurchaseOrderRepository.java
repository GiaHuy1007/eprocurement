package com.eproc.po;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByBuyerOrgIdOrderByCreatedAtDesc(Long buyerOrgId);

    List<PurchaseOrder> findBySupplierOrgIdOrderByCreatedAtDesc(Long supplierOrgId);

    Optional<PurchaseOrder> findByIdAndBuyerOrgId(Long id, Long buyerOrgId);

    Optional<PurchaseOrder> findByIdAndSupplierOrgId(Long id, Long supplierOrgId);

    boolean existsByRfqId(Long rfqId);

    boolean existsByPoNumber(String poNumber);
}
