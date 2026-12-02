package com.sampleflow.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 扫码接口限流：按 key 维护 60 秒滑动窗口。
 *
 * <p>当前为单实例内存实现；多实例部署时需替换为 Redis 或网关限流。</p>
 */
@Component
public class ScanRateLimiter {

    @Value("${sampleflow.scan.rate-limit-per-minute:60}")
    private int limitPerMinute;

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    public boolean allow(String key) {
        if (limitPerMinute <= 0) {
            return true;
        }
        long now = Instant.now().getEpochSecond();
        Deque<Long> window = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() >= 60) {
                window.pollFirst();
            }
            if (window.size() >= limitPerMinute) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
