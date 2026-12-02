package me.projects.AICodeTesting.Intercepter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Models.RateLimitingResult;
import me.projects.AICodeTesting.Service.Testing.RateLimitingService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class RateLimitingInterceptor implements HandlerInterceptor {
    private final RateLimitingService rateLimitingService;
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String endPoints=request.getRequestURI();
        String IpAddress =request.getRemoteAddr();
        RateLimitingResult rateLimitingResult=rateLimitingService.check(endPoints, IpAddress);
        if(!rateLimitingResult.isAllowed()){
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Limit Reached\",\"message\":\"Try after"+ rateLimitingResult.getRetryAfterSeconds()+"'s \"}");
            return false;
        }
        return true;
    }
}
