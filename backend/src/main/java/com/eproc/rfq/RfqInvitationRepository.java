package com.eproc.rfq;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RfqInvitationRepository extends JpaRepository<RfqInvitation, Long> {

    List<RfqInvitation> findByRfqIdOrderByInvitedAtAsc(Long rfqId);

    List<RfqInvitation> findByRfqIdIn(Collection<Long> rfqIds);

    List<RfqInvitation> findBySupplierOrgIdOrderByInvitedAtDesc(Long supplierOrgId);

    boolean existsByRfqIdAndSupplierOrgId(Long rfqId, Long supplierOrgId);

    Optional<RfqInvitation> findByRfqIdAndSupplierOrgId(Long rfqId, Long supplierOrgId);
}
