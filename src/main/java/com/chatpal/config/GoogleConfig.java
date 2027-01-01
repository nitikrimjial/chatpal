package com.chatpal.config;

import com.chatpal.security.GoogleRequestCookie;
import com.chatpal.security.HttpCookies;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.client.RestClient;

/**
 * "Continue with Google". Spring Security talks to Google and checks the answer; what it means for an account is
 * decided by the success handler. Without a Google key, none of this is switched on and the button is not shown.
 */
@Configuration
class GoogleConfig {

    private static final Logger log = LoggerFactory.getLogger(GoogleConfig.class);
    private static final String GOOGLE = "google";
    private static final Duration PATIENCE = Duration.ofSeconds(10);

    @Bean
    ClientRegistrationRepository registrations(@Value("${chatpal.google.client-id}") String id,
            @Value("${chatpal.google.client-secret}") String secret) {
        if (id.isBlank() || secret.isBlank()) {
            log.info("Google login is off, because CHATPAL_GOOGLE_CLIENT_ID and CHATPAL_GOOGLE_CLIENT_SECRET are not both set");
            return new InMemoryClientRegistrationRepository(Map.of());
        }
        return new InMemoryClientRegistrationRepository(
                CommonOAuth2Provider.GOOGLE.getBuilder(GOOGLE).clientId(id.strip()).clientSecret(secret.strip()).build());
    }

    /** Tells the pages whether to show the button. */
    @Bean
    ServletContextInitializer googleButton(ClientRegistrationRepository registrations) {
        return context -> context.setAttribute("googleLogin", registrations.findByRegistrationId(GOOGLE) != null);
    }

    @Bean
    GoogleLogin googleLogin(ClientRegistrationRepository registrations, HttpCookies cookies, AuthenticationSuccessHandler accounts) {
        return new GoogleLogin(registrations, cookies, accounts);
    }

    record GoogleLogin(ClientRegistrationRepository registrations, HttpCookies cookies, AuthenticationSuccessHandler accounts) {

        void addTo(HttpSecurity http) throws Exception {
            ClientRegistration google = registrations.findByRegistrationId(GOOGLE);
            if (google == null) {
                return;
            }
            DefaultOAuth2AuthorizationRequestResolver requests = new DefaultOAuth2AuthorizationRequestResolver(registrations);
            requests.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce().andThen(
                    // People with several Google accounts can choose, instead of always getting the last one.
                    request -> request.additionalParameters(more -> more.put("prompt", "select_account"))));
            http.oauth2Login(login -> login
                    .loginPage("/login")
                    .clientRegistrationRepository(registrations)
                    .authorizedClientRepository(new ForgetTokens())
                    .authorizationEndpoint(start -> start.authorizationRequestResolver(requests)
                            .authorizationRequestRepository(new GoogleRequestCookie(cookies, google)))
                    .tokenEndpoint(exchange -> exchange.accessTokenResponseClient(tokenClient()))
                    // The signed answer already holds the name and address, so there is nothing more to ask Google.
                    .userInfoEndpoint(info -> info.oidcUserService(
                            answer -> new DefaultOidcUser(List.of(), answer.getIdToken())))
                    .successHandler(accounts)
                    .failureHandler(GoogleLogin::failed));
        }

        private static void failed(HttpServletRequest request, HttpServletResponse response, AuthenticationException problem)
                throws java.io.IOException {
            boolean cancelled = problem instanceof OAuth2AuthenticationException e && "access_denied".equals(e.getError().getErrorCode());
            if (!cancelled) {
                log.warn("A Google login failed: {}", problem.getMessage());
            }
            response.sendRedirect(cancelled ? "/login?google=cancelled" : "/login?google=failed");
        }

        /** Spring's own version waits for an answer without any limit. */
        private static RestClientAuthorizationCodeTokenResponseClient tokenClient() {
            JdkClientHttpRequestFactory requests =
                    new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(PATIENCE).build());
            requests.setReadTimeout(PATIENCE);
            RestClientAuthorizationCodeTokenResponseClient client = new RestClientAuthorizationCodeTokenResponseClient();
            client.setRestClient(RestClient.builder().requestFactory(requests)
                    .configureMessageConverters(converters -> converters
                            .addCustomConverter(new FormHttpMessageConverter())
                            .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter()))
                    .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler()).build());
            return client;
        }
    }

    /** ChatPal never does anything in someone's Google account, so it doesn't keep the keys to it. */
    private static class ForgetTokens implements OAuth2AuthorizedClientRepository {

        @Override
        public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String id, Authentication user, HttpServletRequest request) {
            return null;
        }

        @Override
        public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication user, HttpServletRequest request,
                HttpServletResponse response) {
            // Nothing is kept.
        }

        @Override
        public void removeAuthorizedClient(String id, Authentication user, HttpServletRequest request, HttpServletResponse response) {
            // Nothing was kept.
        }
    }
}
