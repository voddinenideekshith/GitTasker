package com.example.springdemo.security;

import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.ArrayList;
import java.util.List;

/**
 * Stable owner identity for tasks and comments.
 *
 * GitHub logins are mutable (a renamed account frees its old login for
 * someone else), so records are keyed by the immutable numeric GitHub user
 * id as {@code github:<id>} whenever the OAuth profile provides it.
 *
 * Migration/compatibility: tasks created before this change store the bare
 * login in {@code owner}. Lookups therefore match any of {@link #keys()}
 * (stable key first, legacy login second), new records always store the
 * stable key, and updating a legacy record rewrites its owner to the stable
 * key. Once no legacy rows remain, the login fallback can be dropped.
 */
public record OwnerIdentity(String stableKey, String login) {

    public static OwnerIdentity of(OAuth2User principal) {
        if (principal == null) {
            return new OwnerIdentity("anonymous", "anonymous");
        }
        Object id = principal.getAttribute("id");
        String login = principal.getAttribute("login");
        return fromAttributes(id, login);
    }

    static OwnerIdentity fromAttributes(Object id, String login) {
        String safeLogin = (login == null || login.isBlank()) ? "anonymous" : login.trim();
        if (id instanceof Number number) {
            return new OwnerIdentity("github:" + number.longValue(), safeLogin);
        }
        if (id instanceof String text && !text.isBlank()) {
            return new OwnerIdentity("github:" + text.trim(), safeLogin);
        }
        // No numeric id in the profile: fall back to the login as the key so
        // behaviour matches pre-migration records.
        return new OwnerIdentity(safeLogin, safeLogin);
    }

    /** All owner values that may belong to this user, stable key first. */
    public List<String> keys() {
        List<String> keys = new ArrayList<>();
        keys.add(stableKey);
        if (!login.equals(stableKey)) {
            keys.add(login);
        }
        return List.copyOf(keys);
    }
}
