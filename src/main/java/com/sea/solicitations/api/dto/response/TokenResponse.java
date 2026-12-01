package com.sea.solicitations.api.dto.response;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, String role) {
}
