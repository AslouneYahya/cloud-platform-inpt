package ma.inpt.cloud.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2ClientConfigurationTest {

    private final OAuth2ClientConfiguration configuration = new OAuth2ClientConfiguration();

    @Test
    void missingCredentialsDoNotRegisterProviders() {
        ClientRegistrationRepository repository =
                configuration.clientRegistrationRepository("", "", "", "");

        assertNull(repository.findByRegistrationId("google"));
        assertNull(repository.findByRegistrationId("github"));
    }

    @Test
    void configuredProvidersUseApiCallbackAndOnlyKnownRegistrations() {
        ClientRegistrationRepository repository = configuration.clientRegistrationRepository(
                "google-id", "google-secret", "github-id", "github-secret");

        assertNotNull(repository.findByRegistrationId("google"));
        assertNotNull(repository.findByRegistrationId("github"));
        assertEquals("{baseUrl}/api/auth/login/oauth2/code/{registrationId}",
                repository.findByRegistrationId("google").getRedirectUri());
        assertNull(repository.findByRegistrationId("other"));
    }
}
