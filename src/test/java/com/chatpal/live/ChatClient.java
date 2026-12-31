package com.chatpal.live;

import com.jayway.jsonpath.JsonPath;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/** One open browser tab: connects like the chat page does and collects the events it is sent. */
final class ChatClient {

    private static final Duration PATIENCE = Duration.ofSeconds(5);

    private final StompSession session;
    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();

    private ChatClient(StompSession session) {
        this.session = session;
    }

    /** Fails if the server refuses the connection. */
    static StompSession connect(int port, WebSocketHttpHeaders headers) throws Exception {
        return new WebSocketStompClient(new StandardWebSocketClient())
                .connectAsync("ws://localhost:" + port + "/ws", headers, new StompSessionHandlerAdapter() { })
                .get(PATIENCE.toSeconds(), TimeUnit.SECONDS);
    }

    static ChatClient open(int port, String token) throws Exception {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add("Cookie", "chatpal_token=" + token);
        ChatClient client = new ChatClient(connect(port, headers));
        client.subscribe("/user/queue/events");
        client.waitUntilListening();
        return client;
    }

    void subscribe(String destination) {
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });
    }

    /** Subscriptions are not confirmed, so ask for an error until one comes back. */
    private void waitUntilListening() throws InterruptedException {
        for (int attempt = 0; attempt < 50; attempt++) {
            sendMessage(0, "", "ready?");
            String event = received.poll(100, TimeUnit.MILLISECONDS);
            if (event != null) {
                while (event != null) {
                    event = received.poll(100, TimeUnit.MILLISECONDS);
                }
                return;
            }
        }
        throw new AssertionError("No events arrive on this connection");
    }

    void sendMessage(long conversationId, String content, String clientId) {
        send("/app/message.send", "{\"conversationId\": %d, \"content\": \"%s\", \"clientId\": \"%s\"}"
                .formatted(conversationId, content, clientId));
    }

    void send(String destination, String json) {
        StompHeaders headers = new StompHeaders();
        headers.setDestination(destination);
        headers.set("content-type", "application/json");
        synchronized (session) {
            session.send(headers, json.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** The next event of this type, skipping others. */
    Event next(String type) throws InterruptedException {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        List<String> skipped = new ArrayList<>();
        while (true) {
            String json = received.poll(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (json == null) {
                throw new AssertionError("No " + type + " event arrived, only " + skipped);
            }
            Event event = new Event(json);
            if (event.type().equals(type)) {
                return event;
            }
            skipped.add(json);
        }
    }

    /** Every event that arrives within a moment, for checking that something is not sent. */
    List<Event> soon() throws InterruptedException {
        TimeUnit.MILLISECONDS.sleep(400);
        List<String> events = new ArrayList<>();
        received.drainTo(events);
        return events.stream().map(Event::new).toList();
    }

    void close() {
        if (session.isConnected()) {
            session.disconnect();
        }
    }

    record Event(String json) {

        String type() {
            return get("$.type");
        }

        <T> T get(String path) {
            return JsonPath.read(json, path);
        }

        long number(String path) {
            return this.<Number>get(path).longValue();
        }
    }
}
