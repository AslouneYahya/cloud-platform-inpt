package ma.inpt.cloud.auth.oauth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Loads GitHub's profile and accepts only its primary, verified email address.
 * GitHub's {@code /user} endpoint may omit email for private addresses, so the
 * authorized {@code user:email} scope is used to resolve a verified address.
 */
@Service
public class GitHubOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private static final String GITHUB_REGISTRATION_ID = "github";
    private static final String GITHUB_EMAILS_URI = "https://api.github.com/user/emails";

    private final OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate;
    private final RestClient restClient;

    @Autowired
    public GitHubOAuth2UserService(RestClient.Builder restClientBuilder) {
        this(restClientBuilder.build(), new DefaultOAuth2UserService());
    }

    GitHubOAuth2UserService(
            RestClient restClient,
            OAuth2UserService<OAuth2UserRequest, OAuth2User> delegate) {
        this.restClient = restClient;
        this.delegate = delegate;
    }

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) {
        if (!GITHUB_REGISTRATION_ID.equals(
                userRequest.getClientRegistration().getRegistrationId())) {
            return delegate.loadUser(userRequest);
        }

        OAuth2User user = delegate.loadUser(userRequest);
        Object subject = user.getAttribute("id");
        if (subject == null) {
            throw authenticationFailure("GitHub did not provide a stable account identifier");
        }

        List<Map<String, Object>> emails;
        try {
            emails = restClient.get()
                    .uri(GITHUB_EMAILS_URI)
                    .headers(headers -> {
                        headers.setBearerAuth(userRequest.getAccessToken().getTokenValue());
                        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
                        headers.set("User-Agent", "INPT-Cloud-Platform");
                    })
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientException exception) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_user_info", "Unable to verify GitHub account email", null),
                    exception);
        }

        String verifiedPrimaryEmail = emails == null ? null : emails.stream()
                .filter(Objects::nonNull)
                .filter(email -> Boolean.TRUE.equals(email.get("primary")))
                .filter(email -> Boolean.TRUE.equals(email.get("verified")))
                .map(email -> email.get("email"))
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .findFirst()
                .orElse(null);
        if (verifiedPrimaryEmail == null || verifiedPrimaryEmail.isBlank()) {
            throw authenticationFailure("GitHub account has no verified primary email");
        }

        Map<String, Object> attributes = new java.util.HashMap<>(user.getAttributes());
        attributes.put("email", verifiedPrimaryEmail);
        attributes.put("email_verified", true);
        List<GrantedAuthority> authorities = List.copyOf(user.getAuthorities());
        return new DefaultOAuth2User(authorities, attributes, "id");
    }

    private static OAuth2AuthenticationException authenticationFailure(String description) {
        return new OAuth2AuthenticationException(
                new OAuth2Error("invalid_user_info", description, null));
    }
}
