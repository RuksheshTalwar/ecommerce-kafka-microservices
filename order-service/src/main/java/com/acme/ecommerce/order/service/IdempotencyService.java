package com.acme.ecommerce.order.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class IdempotencyService {
    private final StringRedisTemplate redis;

    public IdempotencyService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean registerOnce(String key, Duration ttl) {
        Boolean set = redis.opsForValue().setIfAbsent("idem:" + key, "1", ttl);
        return Boolean.TRUE.equals(set);
    }
}
