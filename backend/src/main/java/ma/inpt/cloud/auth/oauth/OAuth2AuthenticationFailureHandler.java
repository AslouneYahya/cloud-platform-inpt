package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Returns provider failures to the existing sign-in experience without details. */
@Slf4j
@Component
public class OAuth2AuthenticationFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        HttpSession session = request.getSession(false);
        boolean linkAttempt = session != null
                && session.getAttribute(OAuthSessionAttributes.LINK_USER_ID) != null;
        if (session != null) {
            OAuthSessionAttributes.clearLinkIntent(session);
        }
        log.info("OAuth provider authentication failed; linkAttempt={}", linkAttempt);
        OAuthSessionAttributes.clearRejectedProviderAuthentication(request);
        response.sendRedirect(linkAttempt ? "/dashboard?oauth=link-failed" : "/login?oauth=failed");
    }
}
