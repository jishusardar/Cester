package me.projects.AICodeTesting.Config;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Forwards the active user's shared JWT on outbound {@code RestClient} calls to downstream microservices.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClientCustomizer jwtForwardingRestClientCustomizer() {
        return builder -> builder.requestInterceptor((request, body, execution) -> {
            if (request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION) == null) {
                String token = resolveOutboundJwt();
                if (token != null && !token.isBlank()) {
                    request.getHeaders().setBearerAuth(token);
                }
            }
            return execution.execute(request, body);
        });
    }

    static String resolveOutboundJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getCredentials() instanceof String token && !token.isBlank()) {
            return token;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest servletRequest = attrs.getRequest();
            HttpSession session = servletRequest.getSession(false);
            if (session != null) {
                Object sessionToken = session.getAttribute(SecurityConfig.JWT_SESSION_ATTRIBUTE);
                if (sessionToken instanceof String token && !token.isBlank()) {
                    return token;
                }
            }
            Cookie[] cookies = servletRequest.getCookies();
            if (cookies != null) {
                for (Cookie cookie : cookies) {
                    if (SecurityConfig.JWT_COOKIE_NAME.equals(cookie.getName())
                            && cookie.getValue() != null
                            && !cookie.getValue().isBlank()) {
                        return cookie.getValue();
                    }
                }
            }
        }
        return null;
    }
}
