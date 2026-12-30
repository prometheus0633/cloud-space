package com.example.cloud.auth;

import java.util.List;
import java.util.UUID;

/** The logged-in user, as kept in the session. */
public class AccountPrincipal extends org.springframework.security.core.userdetails.User {

    private final UUID id;

    AccountPrincipal(User user) {
        super(user.getEmail(), user.getPasswordHash(), List.of());
        this.id = user.getId();
    }

    public UUID getId() {
        return id;
    }
}
