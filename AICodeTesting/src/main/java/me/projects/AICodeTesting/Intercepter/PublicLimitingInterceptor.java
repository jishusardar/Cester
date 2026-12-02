package me.projects.AICodeTesting.Intercepter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Service.Testing.PublicEndpointService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
@Component
@RequiredArgsConstructor
public class PublicLimitingInterceptor implements HandlerInterceptor {
    private final PublicEndpointService publicEndpointService;
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String endpoint=request.getRequestURI();
        String ip_Address=request.getRemoteAddr();
        boolean flag=publicEndpointService.check(ip_Address,endpoint);
        if(!flag){
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Limit Reached\",\"message\":\"Sign In To Continue \"}");
            return false;
        }
        return true;
    }
}

