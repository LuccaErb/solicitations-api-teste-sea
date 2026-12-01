package com.sea.solicitations.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.application.service.AdminUserService;

@Component
@RequiredArgsConstructor
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminUserService adminUserService;
    private final BootstrapAdminProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (properties.email() == null || properties.password() == null) {
            log.warn("app.bootstrap.admin não configurado: nenhum ADMIN inicial será criado.");
            return;
        }
        String name = properties.name() == null ? "Administrador" : properties.name();
        if (adminUserService.ensureInitialAdmin(name, properties.email(), properties.password())) {
            log.info("ADMIN inicial criado: {}", properties.email());
        }
    }
}
