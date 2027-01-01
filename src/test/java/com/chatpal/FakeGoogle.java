package com.chatpal;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

/** A small server that answers like Google, with its own signing key. */
@TestConfiguration
public class FakeGoogle {

    public static final String CLIENT_ID = "test-client";

    @Bean(destroyMethod = "stop")
    Server google() throws Exception {
        return new Server();
    }

    @Bean
    @Primary
    ClientRegistrationRepository fakeRegistration(Server google) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(CLIENT_ID).clientSecret("test-secret").authorizationUri(google.address() + "/auth")
                .tokenUri(google.address() + "/token").jwkSetUri(google.address() + "/certs").build());
    }

    public static class Server {

        private final RSAKey key = new RSAKeyGenerator(2048).keyID("real").generate();
        private final RSAKey otherKey = new RSAKeyGenerator(2048).keyID("real").generate();
        private final HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        private volatile String idToken;
        private volatile String tokenRequest;
        private volatile String email = "asha.kumar@gmail.com";
        private volatile String name = "Asha Kumar";

        Server() throws Exception {
            server.createContext("/certs", exchange -> answer(exchange, new JWKSet(key).toString()));
            server.createContext("/auth", this::logIn);
            server.createContext("/token", exchange -> {
                tokenRequest = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                answer(exchange, "{\"access_token\":\"unused\",\"token_type\":\"Bearer\",\"expires_in\":3600,\"id_token\":\"" + idToken + "\"}");
            });
            server.start();
        }

        /** From now on, Google's own page sends everyone back as this person. */
        public void isUsedBy(String email, String name) {
            this.email = email;
            this.name = name;
        }

        /** What Google says about someone whose details are all in order. */
        public static JWTClaimsSet.Builder person(String id, String email, String name, String nonce) {
            Instant now = Instant.now();
            return new JWTClaimsSet.Builder().issuer("https://accounts.google.com").audience(CLIENT_ID).subject(id)
                    .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(3600))).claim("nonce", nonce)
                    .claim("email", email).claim("email_verified", true).claim("name", name);
        }

        private void logIn(HttpExchange exchange) throws IOException {
            Map<String, String> asked = UriComponentsBuilder.fromUri(exchange.getRequestURI()).build().getQueryParams().toSingleValueMap();
            try {
                willSay(person("google-" + email, email, name, asked.get("nonce")).build());
            } catch (Exception e) {
                throw new IOException(e);
            }
            exchange.getResponseHeaders().add("Location", UriUtils.decode(asked.get("redirect_uri"), StandardCharsets.UTF_8)
                    + "?code=one-time-code&state=" + asked.get("state"));
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        }

        public void willSay(JWTClaimsSet claims) throws Exception {
            idToken = signed(claims, key);
        }

        public void willBeImpersonatedSaying(JWTClaimsSet claims) throws Exception {
            idToken = signed(claims, otherKey);
        }

        /** What ChatPal sent to exchange the code. */
        public String tokenRequest() {
            return tokenRequest;
        }

        String address() {
            return "http://localhost:" + server.getAddress().getPort();
        }

        void stop() {
            server.stop(0);
        }

        private static String signed(JWTClaimsSet claims, RSAKey key) throws Exception {
            SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
            token.sign(new RSASSASigner(key));
            return token.serialize();
        }

        private static void answer(HttpExchange exchange, String json) throws IOException {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        }
    }
}
