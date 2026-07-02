package com.acme.ecommerce.common.events;

import java.util.List;

public record InventoryRejected(
        String orderId,
        String reason,
        List<String> missingSkus
) {}
