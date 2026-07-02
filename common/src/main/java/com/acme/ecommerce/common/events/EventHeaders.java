package com.acme.ecommerce.common.events;

public final class EventHeaders {
    public static final String ID = "x-event-id";
    public static final String TYPE = "x-event-type";
    public static final String TIMESTAMP = "x-event-ts";
    public static final String CORRELATION_ID = "x-corr-id";
    public static final String IDEMPOTENCY_KEY = "x-idempotency-key";
    private EventHeaders(){}
}
