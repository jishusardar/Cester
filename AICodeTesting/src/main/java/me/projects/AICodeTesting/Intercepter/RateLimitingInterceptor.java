package me.projects.AICodeTesting.Intercepter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Exception.RateLimitExceededException;
import me.projects.AICodeTesting.Models.RateLimitingResult;
import me.projects.AICodeTesting.Service.Testing.RateLimitingService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class RateLimitingInterceptor implements HandlerInterceptor {
    private final RateLimitingService rateLimitingService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String endPoints = request.getRequestURI();
        String ipAddress = request.getRemoteAddr();
        RateLimitingResult rateLimitingResult = rateLimitingService.check(endPoints, ipAddress);
        if (!rateLimitingResult.isAllowed()) {
            throw new RateLimitExceededException(rateLimitingResult.getRetryAfterSeconds());
        }
        return true;
    }
}
