package com.example.cloud;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.UUID;

import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Runs the whole app against a throwaway PostgreSQL in Docker. */
@SpringBootTest(properties = { "auth.signup-open=true", "storage.default-quota=1000B" })
@AutoConfigureMockMvc
abstract class IntegrationTest {

    static final String PASSWORD = "correct horse battery";

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @TempDir
    static Path storage;

    static {
        postgres.start();
    }

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void storageDir(DynamicPropertyRegistry registry) {
        registry.add("storage.dir", () -> storage.toString());
    }

    static String newEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
    }

    MockHttpSession login(String email) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/auth/login").with(csrf())
                .param("email", email).param("password", PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    MockHttpSession newUser() throws Exception {
        String email = newEmail();
        register(email);
        return login(email);
    }
}
