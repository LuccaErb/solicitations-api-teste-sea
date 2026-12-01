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
        if (adminUserService.ensureInitialAdmin(properties.name(), properties.email(), properties.password())) {
            log.info("ADMIN inicial criado: {}", properties.email());
        }
    }
}
