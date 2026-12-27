package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.http.HttpSession;
import ma.inpt.cloud.auth.service.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2AuthenticationFailureHandlerTest {

    private final OAuth2AuthenticationFailureHandler handler = new OAuth2AuthenticationFailureHandler();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void failedLoginRedirectsWithoutEstablishingSession() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, "stale");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("access_denied"));

        assertEquals("/login?oauth=failed", response.getRedirectedUrl());
        assertNull(request.getSession(false));
    }

    @Test
    void canceledLinkAttemptPreservesLocalSessionAndClearsLinkIntent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        HttpSession session = request.getSession(true);
        session.setAttribute(AuthService.SESSION_USER_ID_KEY, "11111111-1111-1111-1111-111111111111");
        session.setAttribute(OAuthSessionAttributes.LINK_USER_ID, "11111111-1111-1111-1111-111111111111");
        session.setAttribute(OAuthSessionAttributes.LINK_PROVIDER, "github");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("access_denied"));

        assertEquals("/dashboard?oauth=link-failed", response.getRedirectedUrl());
        assertNotNull(request.getSession(false));
        assertEquals("11111111-1111-1111-1111-111111111111",
                session.getAttribute(AuthService.SESSION_USER_ID_KEY));
        assertNull(session.getAttribute(OAuthSessionAttributes.LINK_USER_ID));
        assertNull(session.getAttribute(OAuthSessionAttributes.LINK_PROVIDER));
    }
}
