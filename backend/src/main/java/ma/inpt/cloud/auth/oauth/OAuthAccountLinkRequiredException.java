package ma.inpt.cloud.auth.oauth;

/** Raised when a provider email belongs to a local account that was not linked. */
public class OAuthAccountLinkRequiredException extends RuntimeException {
    public OAuthAccountLinkRequiredException() {
        super("Sign in with your existing account and explicitly link this provider.");
    }
}
