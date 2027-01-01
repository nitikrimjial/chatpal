package com.chatpal.email;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Sends through Brevo's web API, because the free hosting plan blocks the usual mail ports. */
class BrevoMailer implements Mailer {

    static final String ADDRESS = "https://api.brevo.com";
    private static final Duration PATIENCE = Duration.ofSeconds(10);

    private final RestClient service;
    private final String from;

    BrevoMailer(String address, String key, String from) {
        if (key.isBlank() || from.isBlank()) {
            throw new IllegalStateException("BREVO_API_KEY and MAIL_FROM must be set to send email");
        }
        JdkClientHttpRequestFactory requests =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(PATIENCE).build());
        requests.setReadTimeout(PATIENCE);
        this.service = RestClient.builder().baseUrl(address).requestFactory(requests).defaultHeader("api-key", key).build();
        this.from = from;
    }

    @Override
    public void send(String to, String subject, String html) {
        try {
            service.post().uri("/v3/smtp/email").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "sender", Map.of("name", "ChatPal", "email", from),
                            "to", List.of(Map.of("email", to)),
                            "subject", subject,
                            "htmlContent", html))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new MailNotSentException(e);
        }
    }
}
