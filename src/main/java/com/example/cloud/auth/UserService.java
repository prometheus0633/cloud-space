package com.example.cloud.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.cloud.common.ApiException;
import com.example.cloud.config.StorageProperties;

@Service
public class UserService implements UserDetailsService {

    /** BCrypt reads at most 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final StorageProperties storage;
    private final boolean signupOpen;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, StorageProperties storage,
            @Value("${auth.signup-open}") boolean signupOpen) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.storage = storage;
        this.signupOpen = signupOpen;
    }

    public void register(String email, String password) {
        if (!signupOpen) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Sign-up is closed.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This password is too long.");
        }
        User user = new User(normalize(email), passwordEncoder.encode(password), storage.defaultQuota().toBytes());
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT, "This email already has an account.");
        }
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(normalize(email))
                .map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
