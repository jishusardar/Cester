package me.projects.AICodeTesting.Service.OidcService;

import jakarta.servlet.http.HttpSession;
import me.projects.AICodeTesting.Config.SecurityConfig;
import me.projects.AICodeTesting.Exception.BaseAppException;
import me.projects.AICodeTesting.Service.Auth.JwtTokenService;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class CustomOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {
    private final OidcUserService oidcUserService = new OidcUserService();
    private final TestingService testingService;
    private final JwtTokenService jwtTokenService;

    public CustomOidcUserService(TestingService testingService) {
        this(testingService, null);
    }

    @Autowired
    public CustomOidcUserService(TestingService testingService, JwtTokenService jwtTokenService) {
        this.testingService = testingService;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    public @Nullable OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        if (userRequest == null) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_request", "OIDC user request must not be null", null));
        }
        OidcUser oidcUser = oidcUserService.loadUser(userRequest);
        if (oidcUser == null) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("user_info_missing", "OIDC provider returned no user info", null));
        }
        try {
            if (jwtTokenService != null && oidcUser.getSubject() != null && !oidcUser.getSubject().isBlank()) {
                String jwt = jwtTokenService.issueAndStoreToken(
                        oidcUser.getSubject(),
                        oidcUser.getEmail(),
                        oidcUser.getFullName());
                if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                    HttpSession session = attrs.getRequest().getSession(true);
                    session.setAttribute(SecurityConfig.JWT_SESSION_ATTRIBUTE, jwt);
                }
            }
            testingService.RegisterAndUpdateUser(oidcUser);
        } catch (BaseAppException ex) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("user_registration_failed", ex.getMessage(), null), ex);
        } catch (RuntimeException ex) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("user_registration_failed", "Failed to register authenticated user", null), ex);
        }
        return oidcUser;
    }
}
