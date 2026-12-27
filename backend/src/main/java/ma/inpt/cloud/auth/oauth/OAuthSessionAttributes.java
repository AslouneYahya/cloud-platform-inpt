package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import ma.inpt.cloud.auth.service.AuthService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

final class OAuthSessionAttributes {

    static final String LINK_USER_ID = "OAUTH_LINK_USER_ID";
    static final String LINK_PROVIDER = "OAUTH_LINK_PROVIDER";
    static final String LINK_REQUESTED_AT = "OAUTH_LINK_REQUESTED_AT";
    static final long LINK_INTENT_MAX_AGE_MILLIS = 10 * 60 * 1000L;

    private OAuthSessionAttributes() {
    }

    static void clearLinkIntent(HttpSession session) {
        session.removeAttribute(LINK_USER_ID);
        session.removeAttribute(LINK_PROVIDER);
        session.removeAttribute(LINK_REQUESTED_AT);
    }

    static void clearRejectedProviderAuthentication(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (session.getAttribute(AuthService.SESSION_USER_ID_KEY) == null) {
            session.invalidate();
        }
    }
}
