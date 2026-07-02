package com.acme.ecommerce.common.events;

import java.util.List;

public record OrderPlaced(
        String orderId,
        String customerId,
        List<OrderItem> items,
        double totalAmount
) {
    public record OrderItem(String sku, int quantity, double unitPrice) {}
}
