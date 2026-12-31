package com.eproc.approval;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    List<ApprovalRequest> findByRfqIdOrderByCreatedAtDesc(Long rfqId);

    List<ApprovalRequest> findByRfqIdInOrderByCreatedAtDesc(Collection<Long> rfqIds);

    boolean existsByRfqIdAndStatus(Long rfqId, ApprovalStatus status);

    Optional<ApprovalRequest> findFirstByRfqIdAndStatusOrderByDecidedAtDesc(Long rfqId, ApprovalStatus status);
}
