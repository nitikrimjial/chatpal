package com.chatpal.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PwnedPasswordsTest {

    /** SHA-1 of "password" is 5BAA6 followed by this. */
    private static final String REST_OF_PASSWORD = "1E4C9B93F3F0682250B6CF8331B7EE68FD8";

    private final List<String> asked = new CopyOnWriteArrayList<>();
    private String answer = "";
    private HttpServer service;
    private PwnedPasswords passwords;

    @BeforeEach
    void start() throws Exception {
        service = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        service.createContext("/", exchange -> {
            asked.add(exchange.getRequestURI().toString());
            byte[] reply = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        service.start();
        passwords = new PwnedPasswords("http://localhost:" + service.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        service.stop(0);
    }

    @Test
    void recognisesALeakedPassword() {
        answer = "0018A45C4D1DEF81644B54AB7F969B88D65:10\r\n" + REST_OF_PASSWORD + ":9545824\r\n";

        assertThat(passwords.isKnown("password")).isTrue();
    }

    @Test
    void acceptsAPasswordThatWasNeverLeaked() {
        answer = "0018A45C4D1DEF81644B54AB7F969B88D65:10\r\n" + REST_OF_PASSWORD + ":0";

        assertThat(passwords.isKnown("password")).as("entries with a count of 0 are padding").isFalse();
    }

    @Test
    void sendsOnlyTheStartOfTheHash() {
        passwords.isKnown("password");

        assertThat(asked).containsExactly("/range/5BAA6");
    }

    @Test
    void doesNotStopAnyoneWhenTheServiceIsDown() {
        service.stop(0);

        assertThat(passwords.isKnown("password")).isFalse();
    }
}
