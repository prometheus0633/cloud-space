package com.example.cloud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

class AuthTest extends IntegrationTest {

    @Test
    void filesNeedALogin() throws Exception {
        mvc.perform(get("/api/files")).andExpect(status().isUnauthorized());
    }

    @Test
    void changesNeedACsrfToken() throws Exception {
        mvc.perform(post("/api/auth/login").param("email", "a@example.com").param("password", PASSWORD))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        var session = newUser();
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void sameEmailInOtherCaseIsTaken() throws Exception {
        String email = newEmail();
        register(email);
        mvc.perform(registration(email.toUpperCase(), PASSWORD)).andExpect(status().isConflict());
    }

    @Test
    void rejectsBadRegistrations() throws Exception {
        mvc.perform(registration("not-an-email", PASSWORD)).andExpect(status().isBadRequest());
        mvc.perform(registration(newEmail(), "short")).andExpect(status().isBadRequest());
        mvc.perform(registration(newEmail(), "x".repeat(73))).andExpect(status().isBadRequest());
    }

    @Test
    void blocksAnAddressAfterTooManyFailedLogins() throws Exception {
        String email = newEmail();
        register(email);
        for (int i = 0; i < 10; i++) {
            mvc.perform(wrongLogin(email, "203.0.113.7")).andExpect(status().isUnauthorized());
        }
        mvc.perform(wrongLogin(email, "203.0.113.7")).andExpect(status().isTooManyRequests());
        mvc.perform(wrongLogin(email, "203.0.113.8")).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder registration(String email, String password) {
        return post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private static MockHttpServletRequestBuilder wrongLogin(String email, String address) {
        RequestPostProcessor from = request -> {
            request.setRemoteAddr(address);
            return request;
        };
        return post("/api/auth/login").with(csrf()).with(from).param("email", email).param("password", "x".repeat(100));
    }
}
