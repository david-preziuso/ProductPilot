package com.productpilot.common;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimiter {
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public void check(String key, int limitPerMinute) {
        long now = System.currentTimeMillis();
        Deque<Long> window = hits.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000) {
                window.removeFirst();
            }
            if (window.size() >= limitPerMinute) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited", "Too many submissions. Try again in a minute.");
            }
            window.addLast(now);
        }
    }
}
