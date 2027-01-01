package com.chatpal.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Marks the request as logged in when it carries a valid token that has not been ended since. */
public class JwtCookieFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_FILES = List.of("/css/", "/js/", "/fonts/", "/webjars/", "/favicon.svg");

    private final LoginCookie loginCookie;
    private final ActiveLogins logins;

    public JwtCookieFilter(LoginCookie loginCookie, ActiveLogins logins) {
        this.loginCookie = loginCookie;
        this.logins = logins;
    }

    /** Public files look the same to everyone, so they are not worth a question to the database. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return PUBLIC_FILES.stream().anyMatch(request.getRequestURI()::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        loginCookie.read(request).filter(logins::isActive).map(Login::user).ifPresent(user -> {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, AuthorityUtils.NO_AUTHORITIES));
            SecurityContextHolder.setContext(context);
        });
        chain.doFilter(request, response);
    }
}
