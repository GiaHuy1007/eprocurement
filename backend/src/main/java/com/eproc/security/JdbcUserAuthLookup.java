package com.eproc.security;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class JdbcUserAuthLookup implements UserAuthLookup {

    private static final String SQL = """
            SELECT u.id, u.email, u.organization_id, u.role, u.status AS user_status, o.status AS org_status
            FROM users u
            JOIN organizations o ON o.id = u.organization_id
            WHERE u.id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public JdbcUserAuthLookup(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserPrincipal> findByUserId(Long userId) {
        List<UserPrincipal> rows = jdbcTemplate.query(SQL, (rs, rowNum) -> new UserPrincipal(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getLong("organization_id"),
                UserRole.valueOf(rs.getString("role")),
                UserStatus.valueOf(rs.getString("user_status")),
                OrganizationStatus.valueOf(rs.getString("org_status"))
        ), userId);
        return rows.stream().findFirst();
    }
}
