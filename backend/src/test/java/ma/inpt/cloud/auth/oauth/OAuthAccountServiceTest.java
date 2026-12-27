package ma.inpt.cloud.auth.oauth;

import ma.inpt.cloud.user.AccountStatus;
import ma.inpt.cloud.user.OAuthIdentity;
import ma.inpt.cloud.user.OAuthIdentityRepository;
import ma.inpt.cloud.user.User;
import ma.inpt.cloud.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthAccountServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private OAuthIdentityRepository identityRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private OAuthAccountService service;

    @Test
    void createsActiveAccountAndIdentityForFirstVerifiedSignIn() {
        when(identityRepository.findByProviderAndProviderSubject("google", "subject-1"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-random-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        User result = service.signIn("Google", " subject-1 ", " New@Example.com ");

        assertEquals("new@example.com", result.getEmail());
        assertEquals(AccountStatus.ACTIVE, result.getStatus());
        assertEquals("encoded-random-password", result.getPasswordHash());
        ArgumentCaptor<OAuthIdentity> identity = ArgumentCaptor.forClass(OAuthIdentity.class);
        verify(identityRepository).save(identity.capture());
        assertEquals("google", identity.getValue().getProvider());
        assertEquals("subject-1", identity.getValue().getProviderSubject());
        assertSame(result, identity.getValue().getUser());
    }

    @Test
    void refusesToSilentlyLinkWhenVerifiedEmailBelongsToLocalAccount() {
        when(identityRepository.findByProviderAndProviderSubject("github", "42"))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("existing@example.com"))
                .thenReturn(Optional.of(activeUser("existing@example.com")));

        assertThrows(OAuthAccountLinkRequiredException.class,
                () -> service.signIn("github", "42", "existing@example.com"));
        verify(userRepository, never()).save(any());
        verify(identityRepository, never()).save(any());
    }

    @Test
    void resolvesReturningProviderSubjectToSameActiveAccount() {
        User existing = activeUser("person@example.com");
        OAuthIdentity identity = new OAuthIdentity("google", "stable-subject", existing);
        when(identityRepository.findByProviderAndProviderSubject("google", "stable-subject"))
                .thenReturn(Optional.of(identity));

        User result = service.signIn("google", "stable-subject", "updated@example.com");

        assertSame(existing, result);
        verify(userRepository, never()).save(any());
        verify(identityRepository, never()).save(any());
    }

    @Test
    void rejectsLinkingIdentityOwnedByAnotherAccount() {
        User target = activeUser("target@example.com");
        User other = activeUser("other@example.com");
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.findByEmailIgnoreCase("target@example.com")).thenReturn(Optional.empty());
        when(identityRepository.findByProviderAndProviderSubject("github", "already-used"))
                .thenReturn(Optional.of(new OAuthIdentity("github", "already-used", other)));

        assertThrows(OAuthIdentityConflictException.class,
                () -> service.link("github", "already-used", "target@example.com", target.getId()));
        verify(identityRepository, never()).save(any());
    }

    @Test
    void rejectsLinkWhenProviderEmailBelongsToDifferentAccount() {
        User target = activeUser("target@example.com");
        User other = activeUser("other@example.com");
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.findByEmailIgnoreCase("other@example.com")).thenReturn(Optional.of(other));

        assertThrows(OAuthIdentityConflictException.class,
                () -> service.link("google", "new-subject", "other@example.com", target.getId()));
        verify(identityRepository, never()).save(any());
    }

    private static User activeUser(String email) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setStatus(AccountStatus.ACTIVE);
        user.setPasswordHash("encoded");
        return user;
    }
}
