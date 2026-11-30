package com.sea.solicitations.identity.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.identity.security.TokenService;
import com.sea.solicitations.identity.security.TokenService.IssuedToken;
import com.sea.solicitations.identity.service.AuthService;
import com.sea.solicitations.identity.web.dto.request.LoginRequest;
import com.sea.solicitations.identity.web.dto.request.RegisterRequest;
import com.sea.solicitations.identity.web.dto.response.TokenResponse;
import com.sea.solicitations.identity.web.dto.response.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth")
@SecurityRequirements
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;

    public AuthController(AuthService authService, TokenService tokenService) {
        this.authService = authService;
        this.tokenService = tokenService;
    }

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
