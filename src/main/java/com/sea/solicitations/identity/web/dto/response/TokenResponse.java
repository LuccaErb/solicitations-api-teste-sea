package com.sea.solicitations.identity.web.dto.response;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, String role) {
}
