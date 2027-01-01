package com.chatpal.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.endpoint.PkceParameterNames;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;

/**
 * Remembers a login that is under way at Google. Spring would keep it in a session, which ChatPal doesn't have, so the
 * three random values that the answer is checked against travel in a cookie instead.
 */
public class GoogleRequestCookie implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    private static final String NAME = "chatpal_google_request";
    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final Pattern VALUES = Pattern.compile("([\\w=-]+)\\.([\\w=-]+)\\.([\\w=-]+)");

    private final HttpCookies cookies;
    private final ClientRegistration google;

    public GoogleRequestCookie(HttpCookies cookies, ClientRegistration google) {
        this.cookies = cookies;
        this.google = google;
    }

    @Override
    public void saveAuthorizationRequest(OAuth2AuthorizationRequest login, HttpServletRequest request,
            HttpServletResponse response) {
        if (login == null) {
            cookies.clear(response, NAME);
            return;
        }
        cookies.set(response, NAME, String.join(".", login.getState(), login.getAttribute(OidcParameterNames.NONCE),
                login.getAttribute(PkceParameterNames.CODE_VERIFIER)), LIFETIME);
    }

    /** Null unless this browser started the login that is being answered. */
    @Override
    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        Matcher values = VALUES.matcher(cookies.read(request, NAME).orElse(""));
        if (!values.matches() || !values.group(1).equals(request.getParameter(OAuth2ParameterNames.STATE))) {
            return null;
        }
        return OAuth2AuthorizationRequest.authorizationCode()
                .clientId(google.getClientId())
                .authorizationUri(google.getProviderDetails().getAuthorizationUri())
                // Google answers to the address it was given, so this request has the same one.
                .redirectUri(request.getRequestURL().toString())
                .scopes(google.getScopes())
                .state(values.group(1))
                .attributes(attributes -> {
                    attributes.put(OAuth2ParameterNames.REGISTRATION_ID, google.getRegistrationId());
                    attributes.put(OidcParameterNames.NONCE, values.group(2));
                    attributes.put(PkceParameterNames.CODE_VERIFIER, values.group(3));
                })
                .build();
    }

    @Override
    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request, HttpServletResponse response) {
        OAuth2AuthorizationRequest login = loadAuthorizationRequest(request);
        cookies.clear(response, NAME);
        return login;
    }
}
