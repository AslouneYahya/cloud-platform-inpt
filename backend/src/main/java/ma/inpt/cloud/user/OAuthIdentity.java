package ma.inpt.cloud.user;

import com.github.f4b6a3.uuid.UuidCreator;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A stable external identity linked to one platform user.
 * Provider subjects, rather than email addresses, identify returning users.
 */
@Entity
@Table(
    name = "oauth_identities",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_oauth_provider_subject",
            columnNames = {"provider", "provider_subject"}),
        @UniqueConstraint(
            name = "uk_oauth_user_provider",
            columnNames = {"user_id", "provider"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class OAuthIdentity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "provider", nullable = false, length = 20)
    private String provider;

    @Column(name = "provider_subject", nullable = false, length = 255)
    private String providerSubject;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public OAuthIdentity(String provider, String providerSubject, User user) {
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.user = user;
    }

    @PrePersist
    private void prePersist() {
        if (id == null) {
            id = UuidCreator.getTimeOrderedEpoch();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
