package com.acme.ecommerce.order.domain;

import java.time.Instant;
import java.util.List;

public class Order {
    private final String id;
    private final String customerId;
    private final List<Item> items;
    private OrderStatus status;
    private final double total;
    private final Instant createdAt = Instant.now();

    public Order(String id, String customerId, List<Item> items, double total) {
        this.id = id; this.customerId = customerId; this.items = items; this.total = total;
        this.status = OrderStatus.PENDING;
    }
    public String getId(){ return id; }
    public String getCustomerId(){ return customerId; }
    public List<Item> getItems(){ return items; }
    public OrderStatus getStatus(){ return status; }
    public void setStatus(OrderStatus status){ this.status = status; }
    public double getTotal(){ return total; }
    public Instant getCreatedAt(){ return createdAt; }

    public record Item(String sku, int quantity, double unitPrice){}
}
