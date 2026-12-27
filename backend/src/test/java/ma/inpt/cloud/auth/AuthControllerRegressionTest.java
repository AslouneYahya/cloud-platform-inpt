package ma.inpt.cloud.auth;

import ma.inpt.cloud.auth.oauth.GitHubOAuth2UserService;
import ma.inpt.cloud.auth.oauth.OAuth2AuthenticationFailureHandler;
import ma.inpt.cloud.auth.oauth.OAuth2AuthenticationSuccessHandler;
import ma.inpt.cloud.auth.oauth.OAuthAccountService;
import ma.inpt.cloud.auth.service.AuthService;
import ma.inpt.cloud.config.OAuth2ClientConfiguration;
import ma.inpt.cloud.config.SecurityConfig;
import ma.inpt.cloud.user.AccountStatus;
import ma.inpt.cloud.user.OAuthIdentityRepository;
import ma.inpt.cloud.user.User;
import ma.inpt.cloud.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AuthController.class)
@Import({
    SecurityConfig.class,
    OAuth2ClientConfiguration.class,
    OAuth2AuthenticationSuccessHandler.class,
    OAuth2AuthenticationFailureHandler.class
})
@TestPropertySource(properties = {
    "oauth.providers.google.client-id=",
    "oauth.providers.google.client-secret=",
    "oauth.providers.github.client-id=",
    "oauth.providers.github.client-secret="
})
class AuthControllerRegressionTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private AuthService authService;
    @MockBean private UserRepository userRepository;
    @MockBean private OAuthIdentityRepository oauthIdentityRepository;
    @MockBean private OAuthAccountService oauthAccountService;
    @MockBean private GitHubOAuth2UserService gitHubOAuth2UserService;

    @Test
    void registerPreservesCreatedAndConflictContracts() throws Exception {
        when(authService.register(any())).thenReturn("student@inpt.ac.ma");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@inpt.ac.ma\",\"password\":\"Str0ngPass!2026\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Account created"))
                .andExpect(jsonPath("$.data").value("student@inpt.ac.ma"));

        reset(authService);
        doThrow(new RuntimeException("Email already in use")).when(authService).register(any());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@inpt.ac.ma\",\"password\":\"Str0ngPass!2026\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An account with this email address already exists."))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void loginPreservesSuccessFailureRateLimitAndInactiveStatusCodes() throws Exception {
        doAnswer(invocation -> {
            jakarta.servlet.http.HttpSession session = invocation.getArgument(2);
            session.setAttribute(AuthService.SESSION_USER_ID_KEY, "11111111-1111-1111-1111-111111111111");
            return "admin@inpt.ac.ma";
        }).when(authService).login(any(), any(), any());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@inpt.ac.ma\",\"password\":\"Admin1234!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.data.email").value("admin@inpt.ac.ma"))
                .andReturn();

        assertEquals("11111111-1111-1111-1111-111111111111",
                result.getRequest().getSession(false).getAttribute(AuthService.SESSION_USER_ID_KEY));

        doThrow(new RuntimeException("Invalid credentials")).when(authService).login(any(), any(), any());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@inpt.ac.ma\",\"password\":\"WrongPass1!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.data").doesNotExist());

        doThrow(new RuntimeException("Account not active")).when(authService).login(any(), any(), any());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pending@inpt.ac.ma\",\"password\":\"Admin1234!\"}"))
                .andExpect(status().isForbidden());

        doThrow(new RuntimeException("Too many requests")).when(authService).login(any(), any(), any());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@inpt.ac.ma\",\"password\":\"Admin1234!\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void meAndLogoutPreserveExistingSessionContracts() throws Exception {
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        User user = User.builder()
                .id(userId)
                .email("user@inpt.ac.ma")
                .passwordHash("encoded")
                .status(AccountStatus.ACTIVE)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, userId.toString());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Authenticated"))
                .andExpect(jsonPath("$.data.email").value("user@inpt.ac.ma"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"));
        verify(authService).logout(eq(session));
    }
}
