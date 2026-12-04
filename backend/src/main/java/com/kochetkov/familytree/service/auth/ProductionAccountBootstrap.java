package com.kochetkov.familytree.service.auth;

import com.kochetkov.familytree.entity.User;
import com.kochetkov.familytree.repository.UserRepository;
import com.kochetkov.familytree.security.AuthenticationPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProductionAccountBootstrap implements ApplicationRunner {
    private static final int MAX_NAME_LENGTH = 255;
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private final Environment environment;
    private final AuthenticationPolicy policy;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JdbcClient jdbc;

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        String nickname = environment.getProperty("app.bootstrap.nickname", "").strip();
        String password = environment.getProperty("app.bootstrap.password", "");
        if (nickname.isEmpty() && password.isBlank()) return;

        if (nickname.isEmpty() || password.isBlank()) {
            throw new IllegalStateException("Set both APP_BOOTSTRAP_NICKNAME and APP_BOOTSTRAP_PASSWORD");
        }
        if (!policy.canAuthenticate(nickname) || length(nickname) > MAX_NAME_LENGTH) {
            throw new IllegalStateException("APP_BOOTSTRAP_NICKNAME must be at most 255 characters and differ from the demo accounts");
        }
        if (length(password) < MIN_PASSWORD_LENGTH || password.equalsIgnoreCase("password123")
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            throw new IllegalStateException("APP_BOOTSTRAP_PASSWORD must have at least 12 characters and at most 72 UTF-8 bytes");
        }

        String displayName = environment.getProperty("app.bootstrap.display-name", "").strip();
        if (length(displayName) > MAX_NAME_LENGTH) {
            throw new IllegalStateException("APP_BOOTSTRAP_DISPLAY_NAME must have at most 255 characters");
        }

        // Keep account creation idempotent even if two instances start together.
        jdbc.sql("LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE").update();
        var existing = users.findByNickname(nickname);
        if (existing.isPresent()) {
            User user = existing.get();
            if (user.getDeletedAt() != null || !passwordEncoder.matches(password, user.getPasswordHash())) {
                throw new IllegalStateException("The bootstrap nickname already belongs to an account with different credentials or is inactive");
            }
            return;
        }

        User user = new User();
        user.setNickname(nickname);
        user.setDisplayName(displayName.isEmpty() ? nickname : displayName);
        user.setPasswordHash(passwordEncoder.encode(password));
        users.save(user);
    }

    private static int length(String value) {
        return value.codePointCount(0, value.length());
    }
}
