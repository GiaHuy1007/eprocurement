package com.eproc.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;

public class VerificationGateFilter extends OncePerRequestFilter {

    private static final Set<String> UNVERIFIED_ALLOWED_PATHS = Set.of(
            "/api/auth/me",
            "/api/auth/logout",
            "/api/health",
            "/api/files/upload"
    );

    private static final Pattern FILE_DOWNLOAD_PATTERN = Pattern.compile("^/api/files/\\d+/download$");

    private final SecurityJsonErrorWriter errorWriter;

    public VerificationGateFilter(SecurityJsonErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.userStatus() != UserStatus.ACTIVE) {
                errorWriter.write(request, response, HttpServletResponse.SC_FORBIDDEN,
                        "ACCOUNT_LOCKED", "Tài khoản đã bị tạm khóa.");
                return;
            }
            String path = request.getRequestURI();
            // FileStorageService further restricts unverified orgs strictly to their own ORG_CERT files.
            boolean allowedForUnverified = UNVERIFIED_ALLOWED_PATHS.contains(path)
                    || FILE_DOWNLOAD_PATTERN.matcher(path).matches();
            if (!principal.isApprovedOrganization() && !allowedForUnverified) {
                errorWriter.write(request, response, HttpServletResponse.SC_FORBIDDEN,
                        "ORG_NOT_VERIFIED",
                        "Doanh nghiệp chưa được xác minh hoặc đang bị tạm ngưng (" + principal.orgStatus() + ").");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
