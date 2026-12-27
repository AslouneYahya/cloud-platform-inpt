package ma.inpt.cloud.auth.oauth;

import lombok.RequiredArgsConstructor;
import ma.inpt.cloud.user.AccountStatus;
import ma.inpt.cloud.user.OAuthIdentity;
import ma.inpt.cloud.user.OAuthIdentityRepository;
import ma.inpt.cloud.user.User;
import ma.inpt.cloud.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Resolves provider subjects to platform accounts and performs explicit links.
 * Email is used only for safe onboarding checks; it never silently links users.
 */
@Service
@RequiredArgsConstructor
public class OAuthAccountService {

    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("google", "github");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final OAuthIdentityRepository oauthIdentityRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User signIn(String provider, String subject, String verifiedEmail) {
        String normalizedProvider = normalizeProvider(provider);
        String normalizedSubject = requireValue(subject);
        String normalizedEmail = normalizeVerifiedEmail(verifiedEmail);

        var linkedIdentity = oauthIdentityRepository.findByProviderAndProviderSubject(
                normalizedProvider, normalizedSubject);
        if (linkedIdentity.isPresent()) {
            User user = linkedIdentity.get().getUser();
            requireActive(user);
            return user;
        }

        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new OAuthAccountLinkRequiredException();
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(randomUnusablePassword()));
        user.setStatus(AccountStatus.ACTIVE);
        user.setFailedLoginAttempts(0);
        User savedUser = userRepository.save(user);
        oauthIdentityRepository.save(new OAuthIdentity(normalizedProvider, normalizedSubject, savedUser));
        return savedUser;
    }

    @Transactional
    public User link(String provider, String subject, String verifiedEmail, UUID targetUserId) {
        String normalizedProvider = normalizeProvider(provider);
        String normalizedSubject = requireValue(subject);
        String normalizedEmail = normalizeVerifiedEmail(verifiedEmail);

        User target = userRepository.findById(targetUserId)
                .orElseThrow(OAuthAccountUnavailableException::new);
        requireActive(target);

        userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(emailOwner -> !emailOwner.getId().equals(targetUserId))
                .ifPresent(emailOwner -> {
                    throw new OAuthIdentityConflictException();
                });

        var existingIdentity = oauthIdentityRepository.findByProviderAndProviderSubject(
                normalizedProvider, normalizedSubject);
        if (existingIdentity.isPresent()) {
            if (!existingIdentity.get().getUser().getId().equals(targetUserId)) {
                throw new OAuthIdentityConflictException();
            }
            return target;
        }

        if (oauthIdentityRepository.findByUserIdAndProvider(targetUserId, normalizedProvider).isPresent()) {
            throw new OAuthIdentityConflictException();
        }

        oauthIdentityRepository.save(new OAuthIdentity(normalizedProvider, normalizedSubject, target));
        return target;
    }

    private static void requireActive(User user) {
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new OAuthAccountUnavailableException();
        }
    }

    private static String normalizeProvider(String provider) {
        String normalized = requireValue(provider).toLowerCase(Locale.ROOT);
        if (!SUPPORTED_PROVIDERS.contains(normalized)) {
            throw new OAuthAccountUnavailableException();
        }
        return normalized;
    }

    private static String normalizeVerifiedEmail(String email) {
        String normalized = requireValue(email).toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !normalized.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new OAuthAccountUnavailableException();
        }
        return normalized;
    }

    private static String requireValue(String value) {
        if (value == null || value.isBlank()) {
            throw new OAuthAccountUnavailableException();
        }
        return value.trim();
    }

    private static String randomUnusablePassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) + UUID.randomUUID();
    }
}
