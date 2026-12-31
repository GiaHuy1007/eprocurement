package com.eproc.audit;

import com.eproc.security.UserPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class AuditLogService {

    private static final int MAX_IP_LENGTH = 64;

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    public AuditLog log(AuditAction action, String targetType, Long targetId, Map<String, Object> metadata) {
        Long userId = null;
        Long orgId = null;
        String role = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.userId();
            orgId = principal.orgId();
            role = principal.role().name();
        }
        return logExplicit(userId, orgId, role, action, targetType, targetId, metadata);
    }

    public AuditLog logExplicit(Long actorUserId, Long actorOrgId, String actorRole,
                                AuditAction action, String targetType, Long targetId,
                                Map<String, Object> metadata) {
        String metadataJson = toSanitizedJson(metadata);
        String ipAddress = resolveClientIp();
        AuditLog entry = new AuditLog(
                actorUserId, actorOrgId, actorRole, action.name(),
                targetType, targetId, metadataJson, ipAddress
        );
        return auditLogRepository.save(entry);
    }

    private String toSanitizedJson(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(sanitizeMap(metadata));
        } catch (JsonProcessingException ex) {
            return "{\"error\":\"metadata_serialization_failed\"}";
        }
    }

    private Map<String, Object> sanitizeMap(Map<?, ?> source) {
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = entry.getKey().toString();
            String lower = key.toLowerCase(Locale.ROOT);
            if (lower.contains("password") || lower.contains("token") || lower.contains("secret")) {
                continue;
            }
            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested) {
                clean.put(key, sanitizeMap(nested));
            } else {
                clean.put(key, value);
            }
        }
        return clean;
    }

    private String resolveClientIp() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return null;
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : request.getRemoteAddr();
        if (ip == null) {
            return null;
        }
        return ip.length() > MAX_IP_LENGTH ? ip.substring(0, MAX_IP_LENGTH) : ip;
    }
}
