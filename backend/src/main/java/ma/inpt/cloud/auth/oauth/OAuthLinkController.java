package ma.inpt.cloud.auth.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import ma.inpt.cloud.auth.dto.ApiResponse;
import ma.inpt.cloud.auth.service.AuthService;
import ma.inpt.cloud.user.AccountStatus;
import ma.inpt.cloud.user.OAuthIdentity;
import ma.inpt.cloud.user.OAuthIdentityRepository;
import ma.inpt.cloud.user.User;
import ma.inpt.cloud.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Exposes safe OAuth provider availability and starts an explicitly requested
 * provider link for the currently authenticated account.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class OAuthLinkController {

    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("google", "github");

    private final UserRepository userRepository;
    private final OAuthIdentityRepository oauthIdentityRepository;
    private final ClientRegistrationRepository clientRegistrationRepository;

    @GetMapping("/oauth/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> status(HttpServletRequest request) {
        Map<String, Boolean> providers = Map.of(
                "google", clientRegistrationRepository.findByRegistrationId("google") != null,
                "github", clientRegistrationRepository.findByRegistrationId("github") != null
        );

        List<String> linkedProviders = resolveLinkedProviders(request.getSession(false));
        Map<String, Object> data = Map.of(
                "providers", providers,
                "linkedProviders", linkedProviders
        );
        return ResponseEntity.ok(ApiResponse.ok("OAuth status", data));
    }

    @PostMapping(value = "/link/{provider}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Map<String, String>>> beginLink(
            @PathVariable String provider,
            @RequestBody(required = false) Map<String, Object> ignoredBody,
            HttpSession session) {
        String userId = (String) session.getAttribute(AuthService.SESSION_USER_ID_KEY);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Sign in locally before linking a provider."));
        }

        UUID parsedUserId;
        try {
            parsedUserId = UUID.fromString(userId);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Sign in locally before linking a provider."));
        }
        User user = userRepository.findById(parsedUserId).orElse(null);
        if (user == null || user.getStatus() != AccountStatus.ACTIVE) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("This account cannot link a provider."));
        }

        String normalizedProvider = provider.toLowerCase(java.util.Locale.ROOT);
        if (!SUPPORTED_PROVIDERS.contains(normalizedProvider)) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Unsupported sign-in provider."));
        }
        if (clientRegistrationRepository.findByRegistrationId(normalizedProvider) == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("This sign-in provider is not configured."));
        }

        session.setAttribute(OAuthSessionAttributes.LINK_USER_ID, user.getId().toString());
        session.setAttribute(OAuthSessionAttributes.LINK_PROVIDER, normalizedProvider);
        session.setAttribute(OAuthSessionAttributes.LINK_REQUESTED_AT, System.currentTimeMillis());
        String authorizationUrl = "/api/auth/oauth2/authorization/" + normalizedProvider;
        return ResponseEntity.ok(ApiResponse.ok(
                "Provider linking is ready.", Map.of("authorizationUrl", authorizationUrl)));
    }

    private List<String> resolveLinkedProviders(HttpSession session) {
        if (session == null) {
            return List.of();
        }
        Object rawUserId = session.getAttribute(AuthService.SESSION_USER_ID_KEY);
        if (!(rawUserId instanceof String userIdStr)) {
            return List.of();
        }
        UUID parsedUserId;
        try {
            parsedUserId = UUID.fromString(userIdStr);
        } catch (IllegalArgumentException exception) {
            return List.of();
        }
        User user = userRepository.findById(parsedUserId).orElse(null);
        if (user == null || user.getStatus() != AccountStatus.ACTIVE) {
            return List.of();
        }
        return oauthIdentityRepository.findByUserId(parsedUserId).stream()
                .map(OAuthIdentity::getProvider)
                .distinct()
                .sorted()
                .toList();
    }
}
