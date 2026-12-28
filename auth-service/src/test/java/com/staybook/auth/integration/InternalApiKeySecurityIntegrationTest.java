package com.staybook.auth.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.staybook.auth.entity.Auth;
import com.staybook.auth.enums.TypeRole;
import com.staybook.auth.config.TestCacheConfig;
import com.staybook.auth.publisher.AuthEventPublisher;
import com.staybook.auth.repository.AuthRepository;
import com.staybook.auth.repository.VerificationTokenRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestCacheConfig.class)
class InternalApiKeySecurityIntegrationTest {

    private static final String API_KEY = "test-internal-api-key";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthRepository authRepository;

    @Autowired
    private VerificationTokenRepository verificationTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private AuthEventPublisher authEventPublisher;

    private Long userId;

    @BeforeEach
    void setUp() {
        verificationTokenRepository.deleteAll();
        authRepository.deleteAll();

        Auth user = new Auth();
        user.setEmail("internal-user@example.com");
        user.setPassword(passwordEncoder.encode("password"));
        user.setName("Internal");
        user.setSurname("User");
        user.setRole(TypeRole.ROLE_USER);
        user.setEmailVerified(true);
        userId = authRepository.saveAndFlush(user).getId();
    }

    @Test
    void getUserById_WithValidInternalApiKey_ShouldReturnUser() throws Exception {
        mockMvc.perform(get("/internal/users/{userId}", userId)
                .header("X-Internal-Api-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("internal-user@example.com"))
                .andExpect(jsonPath("$.name").value("Internal"));
    }

    @Test
    void getUserById_WithInvalidInternalApiKey_ShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/internal/users/{userId}", userId)
                .header("X-Internal-Api-Key", "wrong-key"))
                .andExpect(status().isUnauthorized());
    }
}
