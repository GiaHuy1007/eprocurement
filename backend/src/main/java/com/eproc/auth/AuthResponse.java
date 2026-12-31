package com.eproc.auth;

public record AuthResponse(String accessToken, UserProfileResponse user) {
}
