package com.sea.solicitations.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.api.dto.request.LoginRequest;
import com.sea.solicitations.api.dto.request.RegisterRequest;
import com.sea.solicitations.api.dto.response.TokenResponse;
import com.sea.solicitations.api.dto.response.UserResponse;
import com.sea.solicitations.application.service.AuthService;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.infrastructure.security.TokenService;
import com.sea.solicitations.infrastructure.security.TokenService.IssuedToken;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth")
@SecurityRequirements
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastro público - cria sempre um usuário CLIENT")
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(authService.register(request.name(), request.email(), request.password()));
    }

    @PostMapping("/login")
    @Operation(summary = "Autentica e retorna um JWT (Bearer)")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        User user = authService.authenticate(request.email(), request.password());
        IssuedToken token = tokenService.issue(user);
        return new TokenResponse(token.value(), "Bearer", token.expiresInSeconds(), user.getRole().name());
    }
}
