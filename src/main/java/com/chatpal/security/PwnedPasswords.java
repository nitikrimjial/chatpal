package com.chatpal.security;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Looks passwords up in the public Pwned Passwords list. Only the first 5 characters of the password's hash are sent.
 * The answer lists every leaked hash that starts that way, and the comparison happens here.
 */
public class PwnedPasswords implements LeakedPasswords {

    private static final Logger log = LoggerFactory.getLogger(PwnedPasswords.class);
    private static final int SENT_CHARACTERS = 5;
    private static final Duration PATIENCE = Duration.ofSeconds(3);

    private final RestClient service;

    public PwnedPasswords(String address) {
        JdkClientHttpRequestFactory requests =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(PATIENCE).build());
        requests.setReadTimeout(PATIENCE);
        this.service = RestClient.builder().baseUrl(address).requestFactory(requests)
                // Hides from anyone watching the connection how long the real answer is.
                .defaultHeader("Add-Padding", "true").build();
    }

    @Override
    public boolean isKnown(String password) {
        String hash = sha1(password);
        try {
            String answer = service.get().uri("/range/{start}", hash.substring(0, SENT_CHARACTERS)).retrieve().body(String.class);
            String rest = hash.substring(SENT_CHARACTERS) + ":";
            return answer != null && answer.lines().anyMatch(line -> line.startsWith(rest) && !line.strip().endsWith(":0"));
        } catch (RestClientException e) {
            // Better to accept a password unchecked than to let nobody sign up.
            log.warn("Could not check a password against known leaks: {}", e.getMessage());
            return false;
        }
    }

    /** The list is keyed by SHA-1. ChatPal never stores this hash. */
    private static String sha1(String password) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
