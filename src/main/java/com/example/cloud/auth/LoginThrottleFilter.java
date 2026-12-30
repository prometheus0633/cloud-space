package com.example.cloud.auth;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Allows a few login attempts per address, then answers 429 until the window ends. */
public class LoginThrottleFilter extends OncePerRequestFilter {

    static final int MAX_ATTEMPTS = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int CLEANUP_SIZE = 10_000;

    private final RequestMatcher login;
    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();

    public LoginThrottleFilter(RequestMatcher login) {
        this.login = login;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !login.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String address = request.getRemoteAddr();
        Instant now = Instant.now();
        if (attempts.size() > CLEANUP_SIZE) {
            attempts.values().removeIf(a -> a.expired(now));
        }
        // Count before checking the password, so parallel guesses can't slip through.
        Attempts current = attempts.compute(address,
                (key, a) -> a == null || a.expired(now) ? new Attempts(1, now.plus(WINDOW)) : a.next());
        if (current.count() > MAX_ATTEMPTS) {
            response.setHeader("Retry-After", String.valueOf(Duration.between(now, current.until()).toSeconds()));
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            return;
        }
        chain.doFilter(request, response);
        if (response.getStatus() == HttpStatus.OK.value()) {
            attempts.remove(address);
        }
    }

    private record Attempts(int count, Instant until) {

        boolean expired(Instant now) {
            return now.isAfter(until);
        }

        Attempts next() {
            return new Attempts(count + 1, until);
        }
    }
}
