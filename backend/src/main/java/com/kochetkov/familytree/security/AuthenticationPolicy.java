package com.kochetkov.familytree.security;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
public class AuthenticationPolicy {
    private static final Set<String> DEMO_NICKNAMES = Set.of("ivan", "maria");

    private final boolean production;

    public AuthenticationPolicy(Environment environment) {
        production = environment.acceptsProfiles(Profiles.of("prod"));
    }

    public boolean registrationEnabled() {
        return !production;
    }

    public boolean canAuthenticate(String nickname) {
        return !production || !DEMO_NICKNAMES.contains(nickname.toLowerCase(Locale.ROOT));
    }
}
