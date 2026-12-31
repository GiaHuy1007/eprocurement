package com.eproc.auth;

import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(UserRole role);

    List<User> findAllByOrderByCreatedAtDesc();

    long countByStatus(UserStatus status);

    long countByRoleAndStatus(UserRole role, UserStatus status);

    @Query("SELECT u.organizationId, COUNT(u) FROM User u GROUP BY u.organizationId")
    List<Object[]> countUsersGroupedByOrganization();
}
