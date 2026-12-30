package com.sentinal.auth;

import com.sentinal.auth.dto.Login;
import com.sentinal.auth.dto.Register;
import com.sentinal.auth.dto.Response;
import com.sentinal.auth.repository.UserRepository;
import com.sentinal.auth.service.AuthService;
import com.sentinal.auth.service.OAuth2ExchangeCodeStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GoogleAuthFlowTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OAuth2ExchangeCodeStore exchangeCodeStore;

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void cleanUsers() {
        userRepository.deleteAll();
    }

    @Test
    void createsGoogleUserAndBlocksPasswordLoginWithoutPassword() {
        Response response = authService.authenticateGoogleUser(
                "google-sub-1",
                "Ada.OAuth@Example.com",
                true,
                "Ada",
                "Lovelace"
        );

        assertThat(response.getToken()).isNotBlank();
        assertThat(response.getEmail()).isEqualTo("ada.oauth@example.com");
        assertThat(response.getFirstName()).isEqualTo("Ada");
        assertThat(response.getUserId()).isNotNull();

        Login passwordAttempt = new Login();
        passwordAttempt.setEmail("ada.oauth@example.com");
        passwordAttempt.setPassword("anything");
        assertThatThrownBy(() -> authService.login(passwordAttempt))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Google");
    }

    @Test
    void linksVerifiedGoogleLoginToExistingLocalAccount() {
        Register register = new Register();
        register.setFirstName("Grace");
        register.setLastName("Hopper");
        register.setEmail("grace@example.com");
        register.setPassword("CorrectHorseBatteryStaple!");
        Response local = authService.register(register);

        Response google = authService.authenticateGoogleUser(
                "google-sub-2",
                "grace@example.com",
                true,
                "Grace",
                "Hopper"
        );

        assertThat(google.getUserId()).isEqualTo(local.getUserId());
        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    void rejectsUnverifiedGoogleEmail() {
        assertThatThrownBy(() -> authService.authenticateGoogleUser(
                "google-sub-3",
                "unverified@example.com",
                false,
                "No",
                "Verify"
        )).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void issuesAndConsumesOneTimeExchangeCodeViaController() throws Exception {
        Response issued = authService.authenticateGoogleUser(
                "google-sub-4",
                "exchange@example.com",
                true,
                "Linus",
                null
        );
        String code = exchangeCodeStore.issueCode(issued);

        mockMvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(false));

        mockMvc.perform(post("/api/auth/oauth2/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(issued.getToken()))
                .andExpect(jsonPath("$.email").value("exchange@example.com"));

        mockMvc.perform(post("/api/auth/oauth2/exchange")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isUnauthorized());
    }
}
