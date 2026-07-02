package com.acme.ecommerce.order.web;

import com.acme.ecommerce.order.service.IdempotencyService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;

@Component
@Order(1)
public class IdempotencyFilter implements Filter {
    private final IdempotencyService idem;

    public IdempotencyFilter(IdempotencyService idem) {
        this.idem = idem;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String key = req.getHeader("Idempotency-Key");
        if (key != null && !key.isBlank()) {
            boolean ok = idem.registerOnce(key, Duration.ofMinutes(10));
            if (!ok) {
                res.setStatus(409);
                res.getWriter().write("Duplicate request");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
