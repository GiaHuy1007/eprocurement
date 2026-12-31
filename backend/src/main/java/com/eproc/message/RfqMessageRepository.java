package com.eproc.message;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RfqMessageRepository extends JpaRepository<RfqMessage, Long> {

    List<RfqMessage> findByRfqIdAndSupplierOrgIdOrderByCreatedAtAsc(Long rfqId, Long supplierOrgId);

    List<RfqMessage> findByRfqIdOrderByCreatedAtAsc(Long rfqId);
}
