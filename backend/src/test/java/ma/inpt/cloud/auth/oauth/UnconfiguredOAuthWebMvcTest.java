package ma.inpt.cloud.auth.oauth;

import ma.inpt.cloud.auth.AuthController;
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

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthController.class, OAuthLinkController.class})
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
class UnconfiguredOAuthWebMvcTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private AuthService authService;
    @MockBean private UserRepository userRepository;
    @MockBean private OAuthIdentityRepository oauthIdentityRepository;
    @MockBean private OAuthAccountService oauthAccountService;
    @MockBean private GitHubOAuth2UserService gitHubOAuth2UserService;

    @Test
    void unconfiguredProvidersFailSafelyWithoutHttp500AndReportUnavailable() throws Exception {
        mockMvc.perform(get("/api/auth/oauth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providers.google").value(false))
                .andExpect(jsonPath("$.data.providers.github").value(false));

        mockMvc.perform(get("/api/auth/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?oauth=unavailable"));

        mockMvc.perform(get("/api/auth/oauth2/authorization/github"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?oauth=unavailable"));

        UUID userId = UUID.fromString("55555555-5555-5555-5555-555555555555");
        when(userRepository.findById(userId)).thenReturn(Optional.of(User.builder()
                .id(userId)
                .email("local@inpt.ac.ma")
                .passwordHash("encoded")
                .status(AccountStatus.ACTIVE)
                .build()));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, userId.toString());

        mockMvc.perform(post("/api/auth/link/google")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isServiceUnavailable());
    }
}
