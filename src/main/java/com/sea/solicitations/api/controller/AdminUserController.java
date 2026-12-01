package com.sea.solicitations.api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.api.dto.request.CreateUserRequest;
import com.sea.solicitations.api.dto.response.UserResponse;
import com.sea.solicitations.application.service.AdminUserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/admin/users")
@Tag(name = "Admin")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria usuário interno (ANALYST ou ADMIN) - apenas ADMIN")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return UserResponse.from(service.create(request.toCommand()));
    }
}
