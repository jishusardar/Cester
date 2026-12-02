package me.projects.AICodeTesting.Config;

import lombok.RequiredArgsConstructor;
import me.projects.AICodeTesting.Intercepter.PublicLimitingInterceptor;
import me.projects.AICodeTesting.Intercepter.RateLimitingInterceptor;
import me.projects.AICodeTesting.Intercepter.TokenIntercepter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class IntercepterConfig implements WebMvcConfigurer {

    private final TokenIntercepter tokenIntercepter;
    private final RateLimitingInterceptor rateLimitingInterceptor;
    private final PublicLimitingInterceptor publicLimitingInterceptor;
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(tokenIntercepter).addPathPatterns("/api/testing/code/**");
        registry.addInterceptor(rateLimitingInterceptor).addPathPatterns(List.of("/api/testing/code/**","/api/testing/audit/**"));
        registry.addInterceptor(publicLimitingInterceptor).addPathPatterns("/api/testing/public/**");
    }
}
