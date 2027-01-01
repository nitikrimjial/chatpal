package com.chatpal.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Uses a real server, because MockMvc does not run JSP pages. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class RealPagesTest {

    @LocalServerPort
    private int port;

    protected final HttpClient browser = HttpClient.newBuilder()
            .cookieHandler(new CookieManager()).followRedirects(HttpClient.Redirect.NORMAL).build();

    protected String open(String page) throws Exception {
        return browser.send(request(page).build(), HttpResponse.BodyHandlers.ofString()).body();
    }

    /** Opens a page, then submits its form with the hidden CSRF field found there. */
    protected String submit(String page, String... namesAndValues) throws Exception {
        boolean differentTarget = namesAndValues.length % 2 == 1;
        String target = differentTarget ? namesAndValues[0] : page;
        String html = browser.send(request(page).build(), HttpResponse.BodyHandlers.ofString()).body();
        Matcher csrf = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(html);
        assertThat(csrf.find()).as("CSRF field on " + page).isTrue();
        // Browsers load a page's styles before anyone can press its buttons.
        browser.send(request("/css/chatpal.css").build(), HttpResponse.BodyHandlers.discarding());

        StringBuilder body = new StringBuilder("_csrf=" + encode(csrf.group(1)));
        for (int i = differentTarget ? 1 : 0; i < namesAndValues.length; i += 2) {
            body.append('&').append(namesAndValues[i]).append('=').append(encode(namesAndValues[i + 1]));
        }
        return browser.send(request(target).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString()).body();
    }

    protected HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
