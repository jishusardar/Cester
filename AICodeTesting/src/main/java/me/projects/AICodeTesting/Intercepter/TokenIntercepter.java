package me.projects.AICodeTesting.Intercepter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import me.projects.AICodeTesting.Exception.InsufficientCreditsException;
import me.projects.AICodeTesting.Exception.UnauthorizedException;
import me.projects.AICodeTesting.Service.Testing.TestingService;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.math.BigDecimal;

@Component
public class TokenIntercepter implements HandlerInterceptor {
    private static final BigDecimal CODE_TALK_COST = new BigDecimal("0.5");
    private static final BigDecimal QUICK_TALK_COST = new BigDecimal("0.1");

    private final TestingService testingService;
    public TokenIntercepter(TestingService testingService) {
        this.testingService = testingService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Object handler) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof OidcUser oidcUser)
                || oidcUser.getSubject() == null
                || oidcUser.getSubject().isBlank()) {
            throw new UnauthorizedException("Authentication required");
        }
        BigDecimal requiredCredits = resolveRequiredCredits(request.getRequestURI());
        if (!testingService.hasEnoughCredits(oidcUser.getSubject(), requiredCredits)) {
            throw new InsufficientCreditsException("Insufficient Credits");
        }
        return true;
    }

    private BigDecimal resolveRequiredCredits(String requestUri) {
        if (requestUri != null && requestUri.endsWith("/code/talk")) {
            return QUICK_TALK_COST;
        }
        return CODE_TALK_COST;
    }
}
