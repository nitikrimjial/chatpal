package com.chatpal.config;

import com.chatpal.security.ActiveLogins;
import com.chatpal.security.JwtCookieFilter;
import com.chatpal.security.LeakedPasswords;
import com.chatpal.security.LoginCookie;
import com.chatpal.security.OpenConnections;
import com.chatpal.security.PwnedPasswords;
import jakarta.servlet.DispatcherType;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
public class SecurityConfig {

    // Only ChatPal's own files may load, so injected scripts would not run even if one slipped in.
    private static final String CONTENT_POLICY = "default-src 'self'; img-src 'self' data:; object-src 'none'; "
            + "base-uri 'none'; form-action 'self'; frame-ancestors 'none'";

    // Page scripts call these addresses and need a plain status, not a redirect to the login page.
    private static final RequestMatcher CALLED_BY_SCRIPTS = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher("/api/**"), PathPatternRequestMatcher.withDefaults().matcher("/ws"));

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, LoginCookie loginCookie, ActiveLogins logins,
            GoogleConfig.GoogleLogin google, OpenConnections connections,
            @Value("${chatpal.secure-cookies}") boolean secureCookies) throws Exception {
        CookieCsrfTokenRepository csrfTokens = new CookieCsrfTokenRepository();
        csrfTokens.setCookieCustomizer(cookie -> cookie.secure(secureCookies).sameSite("Lax"));
        // Create the token before the page starts rendering, while its cookie can still be sent.
        XorCsrfTokenRequestAttributeHandler csrfHandler = new XorCsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);
        LoginUrlAuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");

        google.addTo(http);
        return http
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/login", "/register", "/register/username", "/register/google", "/verify", "/verify/resend",
                                "/forgot", "/reset", "/reset/resend", "/privacy", "/error", "/favicon.svg",
                                "/css/**", "/js/**", "/fonts/**", "/webjars/**").permitAll()
                        .anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new JwtCookieFilter(loginCookie, logins), UsernamePasswordAuthenticationFilter.class)
                // Without sessions, Spring Security takes every request for a new login. By default it would then
                // replace the CSRF token each time and break the forms on pages that are already open.
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens).csrfTokenRequestHandler(csrfHandler)
                        .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, notLoggedIn) -> {
                            if (CALLED_BY_SCRIPTS.matches(request)) {
                                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            } else {
                                loginPage.commence(request, response, notLoggedIn);
                            }
                        })
                        .accessDeniedHandler((request, response, denied) -> {
                            if (CALLED_BY_SCRIPTS.matches(request)) {
                                response.setStatus(HttpStatus.FORBIDDEN.value());
                            } else {
                                response.sendRedirect("/login?expired");
                            }
                        }))
                .logout(logout -> logout
                        .addLogoutHandler((request, response, user) -> {
                            loginCookie.clear(response);
                            connections.closeAll(request);
                        })
                        .logoutSuccessUrl("/login?loggedout"))
                .headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_POLICY))
                        .withObjectPostProcessor(writeHeadersFirst()))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .build();
    }

    /** Tomcat sends a JSP page as soon as it is rendered, so headers added afterwards would be lost. */
    private static ObjectPostProcessor<HeaderWriterFilter> writeHeadersFirst() {
        return new ObjectPostProcessor<>() {
            @Override
            public <T extends HeaderWriterFilter> T postProcess(T filter) {
                filter.setShouldWriteHeadersEagerly(true);
                return filter;
            }
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    LeakedPasswords leakedPasswords() {
        return new PwnedPasswords("https://api.pwnedpasswords.com");
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
