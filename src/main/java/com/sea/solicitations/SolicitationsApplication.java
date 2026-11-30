package com.sea.solicitations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SolicitationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolicitationsApplication.class, args);
    }
}
