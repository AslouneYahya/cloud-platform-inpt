package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Intercepts OAuth authorization redirects before Spring Security's redirect filter
 * so missing or unconfigured providers fail safely back to the login or dashboard UI
 * instead of throwing an uncaught {@code IllegalArgumentException}.
 */
public class OAuth2ProviderAvailabilityFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_BASE_URI = "/api/auth/oauth2/authorization/";

    private final ClientRegistrationRepository clientRegistrationRepository;

    public OAuth2ProviderAvailabilityFilter(ClientRegistrationRepository clientRegistrationRepository) {
        this.clientRegistrationRepository = clientRegistrationRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
        }
        if (path != null && path.startsWith(AUTHORIZATION_BASE_URI)) {
            String registrationId = path.substring(AUTHORIZATION_BASE_URI.length());
            int slashIndex = registrationId.indexOf('/');
            if (slashIndex >= 0) {
                registrationId = registrationId.substring(0, slashIndex);
            }

            if (registrationId.isBlank()
                    || clientRegistrationRepository.findByRegistrationId(registrationId) == null) {
                HttpSession session = request.getSession(false);
                boolean linkAttempt = session != null
                        && session.getAttribute(OAuthSessionAttributes.LINK_USER_ID) != null;
                if (session != null) {
                    OAuthSessionAttributes.clearLinkIntent(session);
                }
                response.sendRedirect(linkAttempt ? "/dashboard?oauth=link-failed" : "/login?oauth=unavailable");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
