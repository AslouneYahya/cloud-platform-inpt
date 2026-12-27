package ma.inpt.cloud.auth.oauth;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubOAuth2UserServiceTest {

    private static final String EMAILS_URI = "https://api.github.com/user/emails";

    @Test
    void usesOnlyGitHubPrimaryVerifiedEmail() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(EMAILS_URI))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer test-access-token"))
                .andExpect(header("User-Agent", "INPT-Cloud-Platform"))
                .andRespond(withSuccess("""
                        [
                          {"email":"unverified@example.com","primary":true,"verified":false},
                          {"email":"verified@example.com","primary":false,"verified":true},
                          {"email":"primary@example.com","primary":true,"verified":true}
                        ]
                        """, MediaType.APPLICATION_JSON));
        GitHubOAuth2UserService service = service(builder.build());

        OAuth2User result = service.loadUser(userRequest());

        assertEquals("12345", result.getAttribute("id").toString());
        assertEquals("primary@example.com", result.getAttribute("email"));
        assertEquals(Boolean.TRUE, result.getAttribute("email_verified"));
        server.verify();
    }

    @Test
    void rejectsGitHubProfileWithoutVerifiedPrimaryEmail() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(EMAILS_URI))
                .andRespond(withSuccess("""
                        [{"email":"unverified@example.com","primary":true,"verified":false}]
                        """, MediaType.APPLICATION_JSON));
        GitHubOAuth2UserService service = service(builder.build());

        assertThrows(OAuth2AuthenticationException.class,
                () -> service.loadUser(userRequest()));
        server.verify();
    }

    @Test
    void wrapsGitHubApiErrorAsOAuth2AuthenticationException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(EMAILS_URI))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        GitHubOAuth2UserService service = service(builder.build());

        assertThrows(OAuth2AuthenticationException.class,
                () -> service.loadUser(userRequest()));
        server.verify();
    }

    private static GitHubOAuth2UserService service(RestClient restClient) {
        return new GitHubOAuth2UserService(restClient, request ->
                new DefaultOAuth2User(
                        List.of(new SimpleGrantedAuthority("ROLE_USER")),
                        Map.of("id", 12345, "login", "octocat"),
                        "id"));
    }

    private static OAuth2UserRequest userRequest() {
        ClientRegistration registration = ClientRegistration.withRegistrationId("github")
                .clientId("test-client")
                .clientSecret("test-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback")
                .scope("read:user", "user:email")
                .authorizationUri("https://github.com/login/oauth/authorize")
                .tokenUri("https://github.com/login/oauth/access_token")
                .userInfoUri("https://api.github.com/user")
                .userNameAttributeName("id")
                .clientName("GitHub")
                .build();
        Instant now = Instant.now();
        OAuth2AccessToken token = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "test-access-token",
                now,
                now.plusSeconds(300),
                registration.getScopes());
        return new OAuth2UserRequest(registration, token);
    }
}
