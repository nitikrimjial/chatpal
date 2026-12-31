package com.chatpal.config;

import com.chatpal.security.OpenConnections;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

/**
 * Live connections. Browsers connect to /ws with their login cookie, send to /app/... and receive everything on
 * /user/queue/events. Spring only accepts connections from ChatPal's own pages, which is what stops other websites
 * from using a visitor's cookie.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final String APP = "/app";
    private static final String EVENTS = "/user/queue/events";
    private static final long HEARTBEAT_TO_BROWSER = 20_000;
    // Browsers slow down pages in the background to one heartbeat a minute.
    private static final long HEARTBEAT_FROM_BROWSER = 60_000;

    private final OpenConnections connections;
    private final TaskScheduler scheduler;

    public WebSocketConfig(OpenConnections connections, @Lazy TaskScheduler messageBrokerTaskScheduler) {
        this.connections = connections;
        this.scheduler = messageBrokerTaskScheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").addInterceptors(connections);
        registry.setPreserveReceiveOrder(true);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.addDecoratorFactory(connections);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes(APP);
        registry.setPreservePublishOrder(true);
        // Heartbeats keep proxies from closing quiet connections, and reveal those that broke without saying so.
        registry.enableSimpleBroker("/queue")
                .setHeartbeatValue(new long[] {HEARTBEAT_TO_BROWSER, HEARTBEAT_FROM_BROWSER}).setTaskScheduler(scheduler);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                return isAllowed(message) ? message : null;
            }
        });
    }

    /** Without this check, a browser could listen to everyone's events or send made-up ones to other people. */
    private static boolean isAllowed(Message<?> message) {
        SimpMessageType type = SimpMessageHeaderAccessor.getMessageType(message.getHeaders());
        String destination = SimpMessageHeaderAccessor.getDestination(message.getHeaders());
        if (type == SimpMessageType.SUBSCRIBE) {
            return EVENTS.equals(destination);
        }
        if (type == SimpMessageType.MESSAGE) {
            return destination != null && destination.startsWith(APP + "/");
        }
        return true;
    }
}
