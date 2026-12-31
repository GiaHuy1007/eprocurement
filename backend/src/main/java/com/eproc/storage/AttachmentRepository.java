package com.eproc.storage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AttachmentEntityType entityType, Long entityId);

    List<Attachment> findByEntityTypeAndEntityIdInOrderByCreatedAtDesc(
            AttachmentEntityType entityType, Collection<Long> entityIds);
}
