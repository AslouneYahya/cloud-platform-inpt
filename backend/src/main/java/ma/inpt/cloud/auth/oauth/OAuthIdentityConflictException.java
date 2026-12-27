package ma.inpt.cloud.auth.oauth;

/** Raised when a provider identity or its email is already owned elsewhere. */
public class OAuthIdentityConflictException extends RuntimeException {
    public OAuthIdentityConflictException() {
        super("This provider account cannot be linked to the current account.");
    }
}
