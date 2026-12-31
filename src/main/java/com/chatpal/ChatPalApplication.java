package com.chatpal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// ChatPal checks passwords itself, so Spring's built-in default user is switched off.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class ChatPalApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatPalApplication.class, args);
    }
}
