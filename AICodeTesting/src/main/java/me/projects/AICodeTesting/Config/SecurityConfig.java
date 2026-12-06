package me.projects.AICodeTesting.Config;

import me.projects.AICodeTesting.Service.Auth.JwtTokenService;
import me.projects.AICodeTesting.Service.OidcService.CustomOidcUserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Duration;

@Configuration
public class SecurityConfig {

    public static final String JWT_SESSION_ATTRIBUTE = "CESTER_JWT";
    public static final String JWT_COOKIE_NAME = "CESTER_JWT";

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity httpSecurity,
            CustomOidcUserService customOidcUserService,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            JwtTokenService jwtTokenService,
            @Value("${app.security.jwt.expiration-seconds:3600}") long expirationSeconds) {
        httpSecurity
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(
                        auth -> auth.requestMatchers("/api/testing/public/**", "/error").permitAll()
                                .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .oauth2Login(oauth ->
                        oauth.userInfoEndpoint(userInfo ->
                                        userInfo.oidcUserService(customOidcUserService)
                                )
                                .successHandler(oidcJwtSuccessHandler(jwtTokenService, expirationSeconds))
                )
                .logout(logout -> logout
                        .logoutUrl("/api/testing/auth/logout")
                        .addLogoutHandler((request, response, authentication) -> {
                            if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidcUser
                                    && oidcUser.getSubject() != null && !oidcUser.getSubject().isBlank()) {
                                jwtTokenService.revokeUserToken(oidcUser.getSubject());
                            }
                            if (request.getSession(false) != null) {
                                request.getSession(false).removeAttribute(JWT_SESSION_ATTRIBUTE);
                            }
                        })
                        .deleteCookies("JSESSIONID", JWT_COOKIE_NAME)
                );
        return httpSecurity.build();
    }

    private static AuthenticationSuccessHandler oidcJwtSuccessHandler(
            JwtTokenService jwtTokenService,
            long expirationSeconds) {
        return (request, response, authentication) -> {
            if (authentication.getPrincipal() instanceof OidcUser oidcUser
                    && oidcUser.getSubject() != null
                    && !oidcUser.getSubject().isBlank()) {
                var session = request.getSession(true);
                Object existingJwt = session.getAttribute(JWT_SESSION_ATTRIBUTE);
                String jwt = (existingJwt instanceof String existing && !existing.isBlank())
                        ? existing
                        : jwtTokenService.issueAndStoreToken(
                                oidcUser.getSubject(),
                                oidcUser.getEmail(),
                                oidcUser.getFullName());
                session.setAttribute(JWT_SESSION_ATTRIBUTE, jwt);
                ResponseCookie cookie = ResponseCookie.from(JWT_COOKIE_NAME, jwt)
                        .httpOnly(true)
                        .path("/")
                        .sameSite("Lax")
                        .maxAge(Duration.ofSeconds(expirationSeconds))
                        .build();
                response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            }
            response.sendRedirect("/api/testing/auth/callback");
        };
    }
}
