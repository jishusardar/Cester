package me.projects.AICodeTesting.Intercepter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Exception.PublicEndpointLimitException;
import me.projects.AICodeTesting.Service.Testing.PublicEndpointService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class PublicLimitingInterceptor implements HandlerInterceptor {
    private final PublicEndpointService publicEndpointService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String endpoint = request.getRequestURI();
        String ipAddress = request.getRemoteAddr();
        boolean allowed = publicEndpointService.check(ipAddress, endpoint);
        if (!allowed) {
            throw new PublicEndpointLimitException("Limit reached. Sign in to continue.");
        }
        return true;
    }
}

