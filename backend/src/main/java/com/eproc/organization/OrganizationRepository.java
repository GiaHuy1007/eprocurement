package com.eproc.organization;

import com.eproc.security.OrganizationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    boolean existsByTaxCode(String taxCode);

    Optional<Organization> findByTaxCode(String taxCode);

    Optional<Organization> findFirstByType(OrganizationType type);

    List<Organization> findByTypeNotOrderByCreatedAtDesc(OrganizationType type);

    List<Organization> findByTypeAndStatusOrderByNameAsc(OrganizationType type, OrganizationStatus status);

    Optional<Organization> findByIdAndTypeAndStatus(Long id, OrganizationType type, OrganizationStatus status);

    boolean existsByIdAndTypeAndStatus(Long id, OrganizationType type, OrganizationStatus status);

    long countByTypeNotAndStatus(OrganizationType type, OrganizationStatus status);
}
