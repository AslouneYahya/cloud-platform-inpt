package ma.inpt.cloud.auth.oauth;

/** Safe, non-account-enumerating rejection for an ineligible or invalid identity. */
public class OAuthAccountUnavailableException extends RuntimeException {
    public OAuthAccountUnavailableException() {
        super("The provider account could not be used to sign in.");
    }
}
