package com.eproc.rfq;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RfqRepository extends JpaRepository<Rfq, Long> {

    List<Rfq> findByBuyerOrgIdOrderByCreatedAtDesc(Long buyerOrgId);

    Optional<Rfq> findByIdAndBuyerOrgId(Long id, Long buyerOrgId);

    boolean existsByCode(String code);
}
