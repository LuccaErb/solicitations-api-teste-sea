package com.sea.solicitations.identity.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.sea.solicitations.identity.service.AdminUserService;

/** Cria o ADMIN inicial na subida (credenciais via ADMIN_EMAIL / ADMIN_PASSWORD). */
@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminUserService adminUserService;
    private final BootstrapAdminProperties properties;

    AdminBootstrap(AdminUserService adminUserService, BootstrapAdminProperties properties) {
        this.adminUserService = adminUserService;
        this.properties = properties;
    }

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
