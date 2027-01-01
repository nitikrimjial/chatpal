package com.chatpal.security;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * Ends live connections together with the login that opened them. The login cookie is only checked when a connection
 * opens, so without this a page would keep receiving messages after logging out. Also limits how much one person can
 * open and send, because everything they send waits in memory until it is handled.
 */
@Component
public class OpenConnections implements HandshakeInterceptor, WebSocketHandlerDecoratorFactory {

    private static final Logger log = LoggerFactory.getLogger(OpenConnections.class);
    private static final String TOKEN = "token";
    private static final int MAX_PER_PERSON = 20;

    private final Map<String, Connection> open = new ConcurrentHashMap<>();
    private final LoginCookie loginCookie;
    private final JwtService jwt;
    private final TaskScheduler scheduler;

    public OpenConnections(LoginCookie loginCookie, JwtService jwt, @Lazy TaskScheduler messageBrokerTaskScheduler) {
        this.loginCookie = loginCookie;
        this.jwt = jwt;
        this.scheduler = messageBrokerTaskScheduler;
    }

    /** Ends every connection that was opened with this browser's login. */
    public void closeAll(HttpServletRequest request) {
        loginCookie.token(request).ifPresent(token ->
                open.values().stream().filter(connection -> connection.token.equals(token)).forEach(Connection::close));
    }

    /** Ends every connection of one person, on all their devices. */
    public void closeAllOf(String username) {
        open.values().stream().filter(connection -> connection.username.equals(username)).forEach(Connection::close);
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler,
            Map<String, Object> attributes) {
        loginCookie.token(((ServletServerHttpRequest) request).getServletRequest())
                .ifPresent(token -> attributes.put(TOKEN, token));
        return attributes.containsKey(TOKEN);
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Exception e) {
        // Nothing to do.
    }

    @Override
    public WebSocketHandler decorate(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                if (add(session)) {
                    super.afterConnectionEstablished(session);
                } else {
                    session.close(CloseStatus.POLICY_VIOLATION);
                }
            }

            @Override
            public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) throws Exception {
                Connection connection = open.get(session.getId());
                if (connection == null) {
                    return;
                }
                if (connection.allowance.take()) {
                    super.handleMessage(session, message);
                } else {
                    log.warn("Closing a connection that sends too much");
                    connection.close();
                }
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
                Connection connection = open.remove(session.getId());
                if (connection != null) {
                    connection.expiry.cancel(false);
                }
                super.afterConnectionClosed(session, status);
            }
        };
    }

    private synchronized boolean add(WebSocketSession session) {
        String username = session.getPrincipal().getName();
        String token = (String) session.getAttributes().get(TOKEN);
        List<Connection> theirs = open.values().stream().filter(connection -> connection.username.equals(username)).toList();
        Instant expiresAt = jwt.expiresAt(token).orElse(null);
        if (theirs.size() >= MAX_PER_PERSON || expiresAt == null) {
            return false;
        }
        open.put(session.getId(), new Connection(session, username, token, new Allowance(),
                scheduler.schedule(() -> close(session), expiresAt)));
        return true;
    }

    private static void close(WebSocketSession session) {
        try {
            session.close(CloseStatus.POLICY_VIOLATION);
        } catch (IOException e) {
            log.debug("A connection was already gone", e);
        }
    }

    private record Connection(WebSocketSession session, String username, String token, Allowance allowance,
            ScheduledFuture<?> expiry) {

        void close() {
            OpenConnections.close(session);
        }
    }

    /** Allows short bursts, but only so many messages a second over time. One connection's messages arrive one by one. */
    private static final class Allowance {

        private static final double PER_SECOND = 20;
        private static final double BURST = 200;

        private double left = BURST;
        private long countedAt = System.nanoTime();

        boolean take() {
            long now = System.nanoTime();
            left = Math.min(BURST, left + (now - countedAt) / 1e9 * PER_SECOND);
            countedAt = now;
            if (left < 1) {
                return false;
            }
            left--;
            return true;
        }
    }
}
