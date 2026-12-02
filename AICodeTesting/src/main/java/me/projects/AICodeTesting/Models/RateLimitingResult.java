package me.projects.AICodeTesting.Models;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
public class RateLimitingResult {
    private boolean allowed;
    private long limit;
    private long remaining;
    private long retryAfterSeconds;
    public static RateLimitingResult from(boolean allowed,long limit,long remaining,long retryAfterSeconds){
        return new RateLimitingResult(allowed,limit,remaining,retryAfterSeconds);
    }
}
