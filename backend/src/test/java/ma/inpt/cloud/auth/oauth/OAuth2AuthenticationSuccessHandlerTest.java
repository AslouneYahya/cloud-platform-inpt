package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.http.HttpSession;
import ma.inpt.cloud.auth.service.AuthService;
import ma.inpt.cloud.user.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OAuth2AuthenticationSuccessHandlerTest {

    private final OAuthAccountService accountService = mock(OAuthAccountService.class);
    private final OAuth2AuthenticationSuccessHandler handler =
            new OAuth2AuthenticationSuccessHandler(accountService);

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void successfulGoogleLoginSetsExistingMeSessionAttribute() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        when(accountService.signIn("google", "google-subject", "user@example.com")).thenReturn(user);
        OAuth2AuthenticationToken authentication = googleAuthentication(true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        HttpSession session = request.getSession(false);
        assertNotNull(session);
        assertEquals(id.toString(), session.getAttribute(AuthService.SESSION_USER_ID_KEY));
        assertEquals("/dashboard?oauth=success", response.getRedirectedUrl());
    }

    @Test
    void successfulGitHubLoginSetsExistingMeSessionAttribute() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        when(accountService.signIn("github", "98765", "dev@example.com")).thenReturn(user);
        OAuth2AuthenticationToken authentication = githubAuthentication(98765, "dev@example.com", true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication);

        HttpSession session = request.getSession(false);
        assertNotNull(session);
        assertEquals(id.toString(), session.getAttribute(AuthService.SESSION_USER_ID_KEY));
        assertEquals("/dashboard?oauth=success", response.getRedirectedUrl());
    }

    @Test
    void rejectsUnverifiedProviderEmailWithoutCallingAccountService() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, googleAuthentication(false));

        verifyNoInteractions(accountService);
        assertEquals("/login?oauth=failed", response.getRedirectedUrl());
        assertNull(request.getSession(false));
    }

    @Test
    void sameEmailLocalConflictRedirectsToLinkRequiredWithoutGrantingSession() throws Exception {
        when(accountService.signIn("google", "google-subject", "user@example.com"))
                .thenThrow(new OAuthAccountLinkRequiredException());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, googleAuthentication(true));

        assertEquals("/login?oauth=link-required", response.getRedirectedUrl());
        assertNull(request.getSession(false));
    }

    @Test
    void unavailableAccountRedirectsToFailedWithoutGrantingSession() throws Exception {
        when(accountService.signIn("github", "98765", "dev@example.com"))
                .thenThrow(new OAuthAccountUnavailableException());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, githubAuthentication(98765, "dev@example.com", true));

        assertEquals("/login?oauth=failed", response.getRedirectedUrl());
        assertNull(request.getSession(false));
    }

    @Test
    void explicitLinkIntentLinksToLocallyAuthenticatedAccount() throws Exception {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        when(accountService.link("google", "google-subject", "user@example.com", id)).thenReturn(user);
        MockHttpServletRequest request = new MockHttpServletRequest();
        HttpSession session = request.getSession(true);
        session.setAttribute(OAuthSessionAttributes.LINK_USER_ID, id.toString());
        session.setAttribute(OAuthSessionAttributes.LINK_PROVIDER, "google");
        session.setAttribute(OAuthSessionAttributes.LINK_REQUESTED_AT, System.currentTimeMillis());
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, googleAuthentication(true));

        assertEquals(id.toString(), session.getAttribute(AuthService.SESSION_USER_ID_KEY));
        assertNull(session.getAttribute(OAuthSessionAttributes.LINK_USER_ID));
        assertEquals("/dashboard?oauth=linked", response.getRedirectedUrl());
    }

    @Test
    void linkConflictPreservesLocalSessionAndRedirectsToLinkFailed() throws Exception {
        UUID id = UUID.randomUUID();
        when(accountService.link("github", "98765", "dev@example.com", id))
                .thenThrow(new OAuthIdentityConflictException());
        MockHttpServletRequest request = new MockHttpServletRequest();
        HttpSession session = request.getSession(true);
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, id.toString());
        session.setAttribute(OAuthSessionAttributes.LINK_USER_ID, id.toString());
        session.setAttribute(OAuthSessionAttributes.LINK_PROVIDER, "github");
        session.setAttribute(OAuthSessionAttributes.LINK_REQUESTED_AT, System.currentTimeMillis());
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, githubAuthentication(98765, "dev@example.com", true));

        assertEquals("/dashboard?oauth=link-failed", response.getRedirectedUrl());
        assertEquals(id.toString(), session.getAttribute(AuthService.SESSION_USER_ID_KEY));
        assertNull(session.getAttribute(OAuthSessionAttributes.LINK_USER_ID));
    }

    private static OAuth2AuthenticationToken googleAuthentication(boolean verified) {
        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "sub", "google-subject",
                        "email", "user@example.com",
                        "email_verified", verified),
                "sub");
        return new OAuth2AuthenticationToken(
                principal, principal.getAuthorities(), "google");
    }

    private static OAuth2AuthenticationToken githubAuthentication(int id, String email, boolean verified) {
        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of(
                        "id", id,
                        "email", email,
                        "email_verified", verified),
                "id");
        return new OAuth2AuthenticationToken(
                principal, principal.getAuthorities(), "github");
    }
}
