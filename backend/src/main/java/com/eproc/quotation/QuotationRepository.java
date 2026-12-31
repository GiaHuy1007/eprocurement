package com.eproc.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuotationRepository extends JpaRepository<Quotation, Long> {

    Optional<Quotation> findByRfqIdAndSupplierOrgId(Long rfqId, Long supplierOrgId);

    Optional<Quotation> findByIdAndSupplierOrgId(Long id, Long supplierOrgId);

    List<Quotation> findBySupplierOrgIdOrderBySubmittedAtDesc(Long supplierOrgId);

    List<Quotation> findBySupplierOrgIdAndRfqIdIn(Long supplierOrgId, Collection<Long> rfqIds);

    List<Quotation> findByRfqIdOrderByTotalPriceAsc(Long rfqId);
}
