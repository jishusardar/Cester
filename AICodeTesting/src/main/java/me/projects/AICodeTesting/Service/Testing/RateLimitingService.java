package me.projects.AICodeTesting.Service.Testing;

import me.projects.AICodeTesting.Models.RateLimitingResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class RateLimitingService {
    private static final long WINDOW_SECONDS=30;
    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<String> rateLimitingScript;
    private final String Limit;

    public RateLimitingService(StringRedisTemplate redisTemplate,
                               @Value("${endpoints.redis.rate.limit}") String Limit) {
        this.Limit=Limit;
        this.redisTemplate = redisTemplate;
        this.rateLimitingScript = new DefaultRedisScript<String>();
        this.rateLimitingScript.setResultType(String.class);
        this.rateLimitingScript.setScriptText(
                "local current = redis.call('INCR', KEYS[1]); " +
                "if current == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]); end; " +
                "local ttl = redis.call('TTL', KEYS[1]); " +
                "return tostring(current) .. ':' .. tostring(ttl);"
        );
    }
    public RateLimitingResult check(String endpoint,String clientIp){
        String key="AiCodeTesting:rate:"+endpoint+":"+clientIp.replace(":","_");
        String result=redisTemplate.execute(rateLimitingScript,
                Collections.singletonList(key),String.valueOf(WINDOW_SECONDS));
        String[] values = result.split(":");

        long current = Long.parseLong(values[0]);

        long ttl = Math.max(Long.parseLong(values[1]), 1);

        long limit = Long.parseLong(Limit);
        return RateLimitingResult.from(current<=limit,limit,Math.max(limit-current,0),ttl);
    }

}
