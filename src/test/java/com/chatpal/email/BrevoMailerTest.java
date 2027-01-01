package com.chatpal.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Talks to a small local server that stands in for the email service. */
class BrevoMailerTest {

    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> key = new AtomicReference<>();
    private int answer = 201;
    private HttpServer service;
    private BrevoMailer mailer;

    @BeforeEach
    void start() throws Exception {
        service = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        service.createContext("/v3/smtp/email", exchange -> {
            key.set(exchange.getRequestHeaders().getFirst("api-key"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = "{\"code\":\"secret detail\"}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(answer, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        service.start();
        mailer = new BrevoMailer("http://localhost:" + service.getAddress().getPort(), "the-key", "chatpal@example.com");
    }

    @AfterEach
    void stop() {
        service.stop(0);
    }

    @Test
    void handsTheEmailToTheService() {
        mailer.send("asha@example.com", "Your code – नमस्ते", "<p>123456</p>");

        assertThat(key).hasValue("the-key");
        assertThat(JsonPath.<String>read(body.get(), "$.sender.email")).isEqualTo("chatpal@example.com");
        assertThat(JsonPath.<String>read(body.get(), "$.sender.name")).isEqualTo("ChatPal");
        assertThat(JsonPath.<String>read(body.get(), "$.to[0].email")).isEqualTo("asha@example.com");
        assertThat(JsonPath.<String>read(body.get(), "$.subject")).isEqualTo("Your code – नमस्ते");
        assertThat(JsonPath.<String>read(body.get(), "$.htmlContent")).isEqualTo("<p>123456</p>");
    }

    @Test
    void reportsWhenTheServiceRefuses() {
        answer = 400;

        assertThatThrownBy(() -> mailer.send("asha@example.com", "Hi", "<p>Hi</p>")).isInstanceOf(MailNotSentException.class);
    }

    @Test
    void reportsWhenTheServiceCannotBeReached() {
        service.stop(0);

        assertThatThrownBy(() -> mailer.send("asha@example.com", "Hi", "<p>Hi</p>")).isInstanceOf(MailNotSentException.class);
    }

    @Test
    void refusesToStartWithoutItsSettings() {
        assertThatThrownBy(() -> new BrevoMailer("http://localhost", " ", "chatpal@example.com"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("BREVO_API_KEY");
        assertThatThrownBy(() -> new BrevoMailer("http://localhost", "key", ""))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MAIL_FROM");
    }
}
