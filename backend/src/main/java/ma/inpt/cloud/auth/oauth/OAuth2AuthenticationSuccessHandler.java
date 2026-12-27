package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.inpt.cloud.auth.service.AuthService;
import ma.inpt.cloud.user.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Bridges successful provider authentication to the existing USER_ID session
 * contract consumed by {@code GET /api/auth/me}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private static final String LOGIN_SUCCESS_PATH = "/dashboard?oauth=success";
    private static final String LINK_SUCCESS_PATH = "/dashboard?oauth=linked";
    private static final String LINK_REQUIRED_PATH = "/login?oauth=link-required";
    private static final String LOGIN_FAILURE_PATH = "/login?oauth=failed";
    private static final String LINK_FAILURE_PATH = "/dashboard?oauth=link-failed";

    private final OAuthAccountService oauthAccountService;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        String provider = null;
        try {
            if (!(authentication instanceof OAuth2AuthenticationToken oauthToken)) {
                throw new OAuthAccountUnavailableException();
            }
            provider = oauthToken.getAuthorizedClientRegistrationId();
            OAuth2User principal = oauthToken.getPrincipal();
            ProviderProfile profile = extractVerifiedProfile(provider, principal);
            HttpSession session = request.getSession(false);
            String linkUserId = session == null ? null
                    : (String) session.getAttribute(OAuthSessionAttributes.LINK_USER_ID);
            String linkProvider = session == null ? null
                    : (String) session.getAttribute(OAuthSessionAttributes.LINK_PROVIDER);
            Long requestedAt = session == null ? null
                    : (Long) session.getAttribute(OAuthSessionAttributes.LINK_REQUESTED_AT);
            boolean linkRequested = linkUserId != null && provider.equals(linkProvider)
                    && requestedAt != null
                    && System.currentTimeMillis() - requestedAt <=
                        OAuthSessionAttributes.LINK_INTENT_MAX_AGE_MILLIS;

            User user;
            if (linkRequested) {
                user = oauthAccountService.link(
                        provider, profile.subject(), profile.email(), UUID.fromString(linkUserId));
                OAuthSessionAttributes.clearLinkIntent(session);
                session.setAttribute(AuthService.SESSION_USER_ID_KEY, user.getId().toString());
                response.sendRedirect(LINK_SUCCESS_PATH);
                return;
            }

            if (session != null && linkUserId != null) {
                OAuthSessionAttributes.clearLinkIntent(session);
            }
            user = oauthAccountService.signIn(provider, profile.subject(), profile.email());
            HttpSession authenticatedSession = request.getSession(true);
            authenticatedSession.setAttribute(AuthService.SESSION_USER_ID_KEY, user.getId().toString());
            response.sendRedirect(LOGIN_SUCCESS_PATH);
        } catch (OAuthAccountLinkRequiredException exception) {
            log.info("OAuth sign-in requires local account linking for provider={}", provider);
            OAuthSessionAttributes.clearRejectedProviderAuthentication(request);
            response.sendRedirect(LINK_REQUIRED_PATH);
        } catch (RuntimeException exception) {
            log.warn("OAuth authentication rejected for provider={} reason={}",
                    provider, exception.getClass().getSimpleName());
            HttpSession session = request.getSession(false);
            boolean linkAttempt = session != null
                    && session.getAttribute(OAuthSessionAttributes.LINK_USER_ID) != null;
            if (session != null) {
                OAuthSessionAttributes.clearLinkIntent(session);
            }
            OAuthSessionAttributes.clearRejectedProviderAuthentication(request);
            response.sendRedirect(linkAttempt ? LINK_FAILURE_PATH : LOGIN_FAILURE_PATH);
        }
    }

    private static ProviderProfile extractVerifiedProfile(String provider, OAuth2User principal) {
        Object verified = principal.getAttribute("email_verified");
        if (!Boolean.TRUE.equals(verified)) {
            throw new OAuthAccountUnavailableException();
        }
        String subject;
        if ("google".equals(provider)) {
            subject = principal.getAttribute("sub");
        } else if ("github".equals(provider)) {
            Object id = principal.getAttribute("id");
            subject = id == null ? null : id.toString();
        } else {
            throw new OAuthAccountUnavailableException();
        }
        String email = principal.getAttribute("email");
        if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw new OAuthAccountUnavailableException();
        }
        return new ProviderProfile(subject, email);
    }

    private record ProviderProfile(String subject, String email) {
    }
}
