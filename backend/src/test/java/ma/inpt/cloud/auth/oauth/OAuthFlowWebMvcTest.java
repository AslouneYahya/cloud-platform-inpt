package ma.inpt.cloud.auth.oauth;

import ma.inpt.cloud.auth.AuthController;
import ma.inpt.cloud.auth.service.AuthService;
import ma.inpt.cloud.config.OAuth2ClientConfiguration;
import ma.inpt.cloud.config.SecurityConfig;
import ma.inpt.cloud.user.AccountStatus;
import ma.inpt.cloud.user.OAuthIdentity;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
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
    "oauth.providers.google.client-id=test-google-client",
    "oauth.providers.google.client-secret=test-google-secret",
    "oauth.providers.github.client-id=test-github-client",
    "oauth.providers.github.client-secret=test-github-secret"
})
class OAuthFlowWebMvcTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private AuthService authService;
    @MockBean private UserRepository userRepository;
    @MockBean private OAuthIdentityRepository oauthIdentityRepository;
    @MockBean private OAuthAccountService oauthAccountService;
    @MockBean private GitHubOAuth2UserService gitHubOAuth2UserService;

    @Test
    void configuredAuthorizationEndpointsRedirectToGoogleAndGitHub() throws Exception {
        mockMvc.perform(get("/api/auth/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("accounts.google.com/o/oauth2/v2/auth")))
                .andExpect(header().string("Location", containsString("redirect_uri=http://localhost/api/auth/login/oauth2/code/google")))
                .andExpect(header().string("Location", org.hamcrest.Matchers.not(containsString("test-google-secret"))));

        mockMvc.perform(get("/api/auth/oauth2/authorization/github"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("github.com/login/oauth/authorize")))
                .andExpect(header().string("Location", containsString("redirect_uri=http://localhost/api/auth/login/oauth2/code/github")))
                .andExpect(header().string("Location", org.hamcrest.Matchers.not(containsString("test-github-secret"))));
    }

    @Test
    void unknownProviderAuthorizationFailsSafelyWithoutHttp500() throws Exception {
        mockMvc.perform(get("/api/auth/oauth2/authorization/unknown"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?oauth=unavailable"));
    }

    @Test
    void oauthStatusExposesBooleansOnlyAndLinkedProvidersOnlyWhenSignedIn() throws Exception {
        mockMvc.perform(get("/api/auth/oauth/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providers.google").value(true))
                .andExpect(jsonPath("$.data.providers.github").value(true))
                .andExpect(jsonPath("$.data.linkedProviders").isEmpty())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("test-google-secret"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("test-github-secret"))));

        UUID userId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        User user = User.builder()
                .id(userId)
                .email("linked@inpt.ac.ma")
                .passwordHash("encoded")
                .status(AccountStatus.ACTIVE)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(oauthIdentityRepository.findByUserId(userId))
                .thenReturn(List.of(new OAuthIdentity("github", "gh-1", user)));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, userId.toString());

        mockMvc.perform(get("/api/auth/oauth/status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedProviders[0]").value("github"));
    }

    @Test
    void explicitLinkRequiresLocalSessionAndSetsIntentAttributes() throws Exception {
        mockMvc.perform(post("/api/auth/link/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        UUID userId = UUID.fromString("44444444-4444-4444-4444-444444444444");
        User user = User.builder()
                .id(userId)
                .email("local@inpt.ac.ma")
                .passwordHash("encoded")
                .status(AccountStatus.ACTIVE)
                .build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, userId.toString());

        mockMvc.perform(post("/api/auth/link/google")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationUrl").value("/api/auth/oauth2/authorization/google"));

        assertEquals(userId.toString(), session.getAttribute(OAuthSessionAttributes.LINK_USER_ID));
        assertEquals("google", session.getAttribute(OAuthSessionAttributes.LINK_PROVIDER));
        assertNotNull(session.getAttribute(OAuthSessionAttributes.LINK_REQUESTED_AT));
    }
}
