package com.acme.ecommerce.order.web;

import com.acme.ecommerce.order.service.IdempotencyService;
import com.acme.ecommerce.order.service.IdempotencyService.StartResult;
import com.acme.ecommerce.order.service.IdempotencyService.StoredResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

@Component
@Order(1)
public class IdempotencyFilter extends OncePerRequestFilter {
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final IdempotencyService idem;

    public IdempotencyFilter(IdempotencyService idem) {
        this.idem = idem;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !"/api/orders".equals(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        String key = request.getHeader(IDEMPOTENCY_KEY);
        if (key == null || key.isBlank()) {
            chain.doFilter(request, response);
            return;
        }

        CachedBodyRequest wrappedRequest = new CachedBodyRequest(request);
        String fingerprint = fingerprint(wrappedRequest);
        StartResult result = idem.start(key, fingerprint, TTL);

        switch (result.status()) {
            case FINGERPRINT_MISMATCH -> {
                response.sendError(HttpStatus.UNPROCESSABLE_ENTITY.value(),
                        "Idempotency-Key was already used with a different request payload");
                return;
            }
            case PROCESSING -> {
                response.sendError(HttpStatus.CONFLICT.value(), "Request with this Idempotency-Key is still processing");
                return;
            }
            case COMPLETED -> {
                replay(response, result.response());
                return;
            }
            case STARTED -> {
                ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
                try {
                    chain.doFilter(wrappedRequest, wrappedResponse);
                    if (wrappedResponse.getStatus() >= 500) {
                        idem.clear(key);
                    } else {
                        idem.complete(
                                key,
                                fingerprint,
                                wrappedResponse.getStatus(),
                                wrappedResponse.getContentType(),
                                wrappedResponse.getContentAsByteArray(),
                                TTL
                        );
                    }
                    wrappedResponse.copyBodyToResponse();
                } catch (IOException | ServletException | RuntimeException ex) {
                    idem.clear(key);
                    throw ex;
                }
            }
        }
    }

    private void replay(HttpServletResponse response, StoredResponse stored) throws IOException {
        response.setStatus(stored.httpStatus());
        if (stored.contentType() != null) {
            response.setContentType(stored.contentType());
        }
        byte[] body = stored.bodyBytes();
        response.setContentLength(body.length);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.getOutputStream().write(body);
    }

    private String fingerprint(CachedBodyRequest request) {
        MessageDigest digest = sha256();
        digest.update(request.getMethod().getBytes(StandardCharsets.UTF_8));
        digest.update((byte) '\n');
        digest.update(request.getServletPath().getBytes(StandardCharsets.UTF_8));
        digest.update((byte) '\n');
        if (request.getQueryString() != null) {
            digest.update(request.getQueryString().getBytes(StandardCharsets.UTF_8));
        }
        digest.update((byte) '\n');
        if (request.getContentType() != null) {
            digest.update(request.getContentType().getBytes(StandardCharsets.UTF_8));
        }
        digest.update((byte) '\n');
        digest.update(request.body());
        return HexFormat.of().formatHex(digest.digest());
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static final class CachedBodyRequest extends jakarta.servlet.http.HttpServletRequestWrapper {
        private final byte[] body;

        private CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            this.body = StreamUtils.copyToByteArray(request.getInputStream());
        }

        private byte[] body() {
            return body;
        }

        @Override
        public jakarta.servlet.ServletInputStream getInputStream() {
            ByteArrayInputStream input = new ByteArrayInputStream(body);
            return new jakarta.servlet.ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return input.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(jakarta.servlet.ReadListener readListener) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public int read() {
                    return input.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
