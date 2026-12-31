package com.freshbulk.dto.auth;

public record RefreshSessionResult(LoginResponse loginResponse, String rawRefreshToken) {
}
