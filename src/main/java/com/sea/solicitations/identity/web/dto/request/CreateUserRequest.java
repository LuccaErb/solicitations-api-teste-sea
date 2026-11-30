package com.sea.solicitations.identity.web.dto.request;

import java.util.Set;

import com.sea.solicitations.identity.service.AdminUserService.CreateUserCommand;
import com.sea.solicitations.shared.security.Role;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Criação de usuários internos pelo ADMIN. role deve ser ANALYST ou ADMIN. */
public record CreateUserRequest(
        @Schema(example = "Ana Analista") @NotBlank @Size(min = 2, max = 120) String name,
        @Schema(example = "ana@sea.local") @NotBlank @Email @Size(max = 160) String email,
        @Schema(example = "Senha@123") @NotBlank @Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres") String password,
        @Schema(allowableValues = {"ANALYST", "ADMIN"}, example = "ANALYST") @NotNull Role role,
        @ArraySchema(schema = @Schema(example = "SP"), arraySchema = @Schema(description = "UFs atendidas; só para ANALYST"))
        Set<String> coverageUfs) {

    public CreateUserRequest {
        name = name == null ? null : name.strip();
        email = email == null ? null : email.strip();
        coverageUfs = coverageUfs == null ? Set.of() : coverageUfs;
    }

    public CreateUserCommand toCommand() {
        return new CreateUserCommand(name, email, password, role, coverageUfs);
    }
}
