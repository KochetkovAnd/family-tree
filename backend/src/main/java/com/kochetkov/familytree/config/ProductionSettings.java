package com.kochetkov.familytree.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import java.nio.charset.StandardCharsets;

@Configuration(proxyBeanMethods = false)
@Profile("prod")
public class ProductionSettings {

    @Bean
    static BeanFactoryPostProcessor validateProductionSettings(Environment environment) {
        return beanFactory -> {
            String databasePassword = environment.getProperty("spring.datasource.password", "");
            if (databasePassword.isBlank() || "root".equals(databasePassword)) {
                throw new IllegalStateException("Set SPRING_DATASOURCE_PASSWORD to a production database password");
            }

            String jwtSecret = environment.getProperty("app.jwt.secret", "");
            if (jwtSecret.isBlank() || jwtSecret.startsWith("dev-only-change-me-")
                    || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
                throw new IllegalStateException("Set APP_JWT_SECRET to a production secret of at least 32 UTF-8 bytes");
            }
        };
    }
}
