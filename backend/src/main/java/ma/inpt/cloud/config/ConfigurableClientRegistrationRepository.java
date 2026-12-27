package ma.inpt.cloud.config;

import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

import java.util.Collection;
import java.util.Map;

/**
 * Client registrations are built only when both deployment credentials exist.
 * An unconfigured provider therefore cannot prevent the password login service
 * from starting.
 */
public final class ConfigurableClientRegistrationRepository
        implements ClientRegistrationRepository, Iterable<ClientRegistration> {

    private final Map<String, ClientRegistration> registrations;

    public ConfigurableClientRegistrationRepository(Collection<ClientRegistration> registrations) {
        this.registrations = registrations.stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        ClientRegistration::getRegistrationId, registration -> registration));
    }

    @Override
    public ClientRegistration findByRegistrationId(String registrationId) {
        return registrations.get(registrationId);
    }

    @Override
    public java.util.Iterator<ClientRegistration> iterator() {
        return registrations.values().iterator();
    }
}
