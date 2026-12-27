package ma.inpt.cloud.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class OAuth2ClientConfiguration {

    private static final String REDIRECT_URI =
            "{baseUrl}/api/auth/login/oauth2/code/{registrationId}";

    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(
            @Value("${oauth.providers.google.client-id:}") String googleClientId,
            @Value("${oauth.providers.google.client-secret:}") String googleClientSecret,
            @Value("${oauth.providers.github.client-id:}") String githubClientId,
            @Value("${oauth.providers.github.client-secret:}") String githubClientSecret) {

        List<ClientRegistration> registrations = new ArrayList<>();
        if (configured(googleClientId, googleClientSecret)) {
            registrations.add(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                    .clientId(googleClientId.trim())
                    .clientSecret(googleClientSecret.trim())
                    .redirectUri(REDIRECT_URI)
                    .scope("openid", "profile", "email")
                    .clientName("Google")
                    .build());
        }
        if (configured(githubClientId, githubClientSecret)) {
            registrations.add(ClientRegistration.withRegistrationId("github")
                    .clientId(githubClientId.trim())
                    .clientSecret(githubClientSecret.trim())
                    .clientName("GitHub")
                    .authorizationGrantType(
                            org.springframework.security.oauth2.core.AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(REDIRECT_URI)
                    .scope("read:user", "user:email")
                    .authorizationUri("https://github.com/login/oauth/authorize")
                    .tokenUri("https://github.com/login/oauth/access_token")
                    .userInfoUri("https://api.github.com/user")
                    .userNameAttributeName("id")
                    .build());
        }
        return new ConfigurableClientRegistrationRepository(registrations);
    }

    private static boolean configured(String clientId, String clientSecret) {
        return clientId != null && !clientId.isBlank()
                && clientSecret != null && !clientSecret.isBlank();
    }
}
