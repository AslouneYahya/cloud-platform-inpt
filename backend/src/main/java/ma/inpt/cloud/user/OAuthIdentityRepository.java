package ma.inpt.cloud.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, UUID> {

    Optional<OAuthIdentity> findByProviderAndProviderSubject(String provider, String providerSubject);

    Optional<OAuthIdentity> findByUserIdAndProvider(UUID userId, String provider);

    List<OAuthIdentity> findByUserId(UUID userId);
}
