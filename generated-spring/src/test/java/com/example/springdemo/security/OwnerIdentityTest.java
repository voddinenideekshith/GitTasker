package com.example.springdemo.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OwnerIdentityTest {

    private static OAuth2User user(Map<String, Object> attributes) {
        return new DefaultOAuth2User(List.of(), attributes, "login");
    }

    @Test
    void numericIdIsStableKeyLoginIsLegacyFallback() {
        OwnerIdentity identity = OwnerIdentity.of(user(Map.of("id", 42, "login", "alice")));
        assertEquals("github:42", identity.stableKey());
        assertEquals("alice", identity.login());
        assertEquals(List.of("github:42", "alice"), identity.keys());
    }

    @Test
    void stringIdAlsoWorks() {
        OwnerIdentity identity = OwnerIdentity.of(user(Map.of("id", "1234567", "login", "bob")));
        assertEquals("github:1234567", identity.stableKey());
    }

    @Test
    void missingIdFallsBackToLogin() {
        OwnerIdentity identity = OwnerIdentity.of(user(Map.of("login", "carol")));
        assertEquals("carol", identity.stableKey());
        assertEquals(List.of("carol"), identity.keys());
    }

    @Test
    void nullPrincipalIsAnonymous() {
        assertEquals("anonymous", OwnerIdentity.of(null).stableKey());
    }
}
