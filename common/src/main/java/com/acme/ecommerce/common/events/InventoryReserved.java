package com.acme.ecommerce.common.events;

import java.util.List;

public record InventoryReserved(
        String orderId,
        List<ReservedItem> items
) {
    public record ReservedItem(String sku, int quantity) {}
}
