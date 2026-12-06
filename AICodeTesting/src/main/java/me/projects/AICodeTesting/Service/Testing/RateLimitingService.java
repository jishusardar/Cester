package me.projects.AICodeTesting.Service.Testing;

import me.projects.AICodeTesting.Exception.ExternalServiceException;
import me.projects.AICodeTesting.Exception.ValidationSupport;
import me.projects.AICodeTesting.Models.RateLimitingResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class RateLimitingService {
    private static final long WINDOW_SECONDS = 30;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<String> rateLimitingScript;
    private final long limit;

    public RateLimitingService(StringRedisTemplate redisTemplate,
                               @Value("${endpoints.redis.rate.limit}") String limitValue) {
        this.limit = parseLimit(limitValue);
        this.redisTemplate = redisTemplate;
        this.rateLimitingScript = new DefaultRedisScript<>();
        this.rateLimitingScript.setResultType(String.class);
        this.rateLimitingScript.setScriptText(
                "local current = redis.call('INCR', KEYS[1]); " +
                "if current == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; " +
                "local ttl = redis.call('TTL', KEYS[1]); " +
                "return tostring(current) .. ':' .. tostring(ttl);"
        );
    }

    public RateLimitingResult check(String endpoint, String clientIp) {
        ValidationSupport.requireNonBlank(endpoint, "endpoint");
        ValidationSupport.requireNonBlank(clientIp, "clientIp");

        String key = "AiCodeTesting:rate:" + endpoint + ":" + clientIp.replace(":", "_");
        String result;
        try {
            result = redisTemplate.execute(
                    rateLimitingScript,
                    Collections.singletonList(key),
                    String.valueOf(WINDOW_SECONDS));
        } catch (DataAccessException ex) {
            throw new ExternalServiceException(
                    "Redis",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Rate limiting store is unavailable",
                    ex);
        }

        if (result == null || !result.contains(":")) {
            throw new ExternalServiceException(
                    "Redis",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Invalid response received from rate limiting store");
        }

        String[] values = result.split(":");
        if (values.length < 2) {
            throw new ExternalServiceException(
                    "Redis",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Malformed rate limiting response: " + result);
        }

        try {
            long current = Long.parseLong(values[0]);
            long ttl = Math.max(Long.parseLong(values[1]), 1);
            return RateLimitingResult.from(current <= limit, limit, Math.max(limit - current, 0), ttl);
        } catch (NumberFormatException ex) {
            throw new ExternalServiceException(
                    "Redis",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Malformed rate limiting counter values",
                    ex);
        }
    }

    private static long parseLimit(String limitValue) {
        try {
            long parsed = Long.parseLong(limitValue);
            if (parsed <= 0) {
                throw new IllegalArgumentException("endpoints.redis.rate.limit must be positive");
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid endpoints.redis.rate.limit value: " + limitValue, ex);
        }
    }
}
