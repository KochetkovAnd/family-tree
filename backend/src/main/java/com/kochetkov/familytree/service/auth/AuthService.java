package com.kochetkov.familytree.service.auth;

import com.kochetkov.familytree.dto.auth.AuthResponse;
import com.kochetkov.familytree.dto.auth.LoginRequest;
import com.kochetkov.familytree.dto.auth.RegisterRequest;
import com.kochetkov.familytree.entity.User;
import com.kochetkov.familytree.exception.ApiException;
import com.kochetkov.familytree.repository.UserRepository;
import com.kochetkov.familytree.security.AuthenticationPolicy;
import com.kochetkov.familytree.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationPolicy policy;

    public AuthService(
            UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
            AuthenticationPolicy policy
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.policy = policy;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!policy.registrationEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "REGISTRATION_DISABLED", "Регистрация отключена");
        }
        String nickname = request.nickname().trim();
        if (userRepository.existsByNickname(nickname)) {
            throw new ApiException(HttpStatus.CONFLICT, "NICKNAME_TAKEN", "Этот никнейм уже занят");
        }

        User user = new User();
        user.setNickname(nickname);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        userRepository.save(user);

        return toAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        String nickname = request.nickname().trim();
        if (!policy.canAuthenticate(nickname)) throw invalidCredentials();
        User user = userRepository.findByNickname(nickname).orElseThrow(AuthService::invalidCredentials);

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw invalidCredentials();
        }

        return toAuthResponse(user);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Неверный никнейм или пароль");
    }

    private AuthResponse toAuthResponse(User user) {
        String token = jwtService.generateToken(user.getId(), user.getNickname());
        return new AuthResponse(
                token,
                jwtService.getExpirationSeconds(),
                user.getId(),
                user.getNickname(),
                user.getDisplayName()
        );
    }
}
