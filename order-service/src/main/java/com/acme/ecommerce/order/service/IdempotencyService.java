package com.acme.ecommerce.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

@Service
public class IdempotencyService {
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public IdempotencyService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public StartResult start(String key, String fingerprint, Duration ttl) {
        StoredResponse processing = StoredResponse.processing(fingerprint);
        Boolean set = redis.opsForValue().setIfAbsent(redisKey(key), write(processing), ttl);
        if (Boolean.TRUE.equals(set)) {
            return StartResult.started();
        }

        StoredResponse existing = read(key).orElse(null);
        if (existing == null) {
            return StartResult.started();
        }
        if (!existing.fingerprint().equals(fingerprint)) {
            return StartResult.fingerprintMismatch();
        }
        if (existing.status() == IdempotencyStatus.PROCESSING) {
            return StartResult.processing();
        }
        return StartResult.completed(existing);
    }

    public void complete(String key, String fingerprint, int httpStatus, String contentType, byte[] body, Duration ttl) {
        StoredResponse response = StoredResponse.completed(
                fingerprint,
                httpStatus,
                contentType,
                Base64.getEncoder().encodeToString(body)
        );
        redis.opsForValue().set(redisKey(key), write(response), ttl);
    }

    public void clear(String key) {
        redis.delete(redisKey(key));
    }

    private Optional<StoredResponse> read(String key) {
        String value = redis.opsForValue().get(redisKey(key));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, StoredResponse.class));
        } catch (JsonProcessingException ex) {
            clear(key);
            return Optional.empty();
        }
    }

    private String write(StoredResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize idempotency response", ex);
        }
    }

    private String redisKey(String key) {
        return "idem:" + key;
    }

    public enum StartStatus {
        STARTED,
        PROCESSING,
        COMPLETED,
        FINGERPRINT_MISMATCH
    }

    public record StartResult(StartStatus status, StoredResponse response) {
        static StartResult started() {
            return new StartResult(StartStatus.STARTED, null);
        }

        static StartResult processing() {
            return new StartResult(StartStatus.PROCESSING, null);
        }

        static StartResult completed(StoredResponse response) {
            return new StartResult(StartStatus.COMPLETED, response);
        }

        static StartResult fingerprintMismatch() {
            return new StartResult(StartStatus.FINGERPRINT_MISMATCH, null);
        }
    }

    public enum IdempotencyStatus {
        PROCESSING,
        COMPLETED
    }

    public record StoredResponse(
            IdempotencyStatus status,
            String fingerprint,
            Integer httpStatus,
            String contentType,
            String body
    ) {
        static StoredResponse processing(String fingerprint) {
            return new StoredResponse(IdempotencyStatus.PROCESSING, fingerprint, null, null, null);
        }

        static StoredResponse completed(String fingerprint, int httpStatus, String contentType, String body) {
            return new StoredResponse(IdempotencyStatus.COMPLETED, fingerprint, httpStatus, contentType, body);
        }

        public byte[] bodyBytes() {
            return body == null ? new byte[0] : Base64.getDecoder().decode(body);
        }
    }
}
