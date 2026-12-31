package com.eproc.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public record UserPrincipal(
        Long userId,
        String email,
        Long orgId,
        UserRole role,
        UserStatus userStatus,
        OrganizationStatus orgStatus
) implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonLocked() {
        return userStatus == UserStatus.ACTIVE;
    }

    @Override
    public boolean isEnabled() {
        return userStatus == UserStatus.ACTIVE;
    }

    public boolean isApprovedOrganization() {
        return orgStatus == OrganizationStatus.APPROVED;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isBuyer() {
        return role == UserRole.BUYER_STAFF
                || role == UserRole.BUYER_APPROVER
                || role == UserRole.BUYER_ADMIN;
    }

    public boolean isBuyerApprover() {
        return role == UserRole.BUYER_APPROVER || role == UserRole.BUYER_ADMIN;
    }

    public boolean isSupplier() {
        return role == UserRole.SUPPLIER;
    }
}
