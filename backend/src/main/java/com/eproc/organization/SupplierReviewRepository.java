package com.eproc.organization;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SupplierReviewRepository extends JpaRepository<SupplierReview, Long> {

    List<SupplierReview> findBySupplierOrgIdOrderByCreatedAtDesc(Long supplierOrgId);

    List<SupplierReview> findBySupplierOrgIdIn(Collection<Long> supplierOrgIds);

    Optional<SupplierReview> findByPoId(Long poId);

    List<SupplierReview> findByPoIdIn(Collection<Long> poIds);

    boolean existsByPoId(Long poId);
}
