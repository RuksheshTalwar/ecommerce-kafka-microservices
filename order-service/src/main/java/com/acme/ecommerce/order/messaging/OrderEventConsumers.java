package com.acme.ecommerce.order.messaging;

import com.acme.ecommerce.common.events.InventoryRejected;
import com.acme.ecommerce.common.events.InventoryReserved;
import com.acme.ecommerce.order.service.OrderService;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@KafkaListener(id = "order-consumer", topics = "inventory.events.v1", groupId = "order-service", containerFactory = "multiTypeKafkaFactory")
public class OrderEventConsumers {

    private final OrderService service;

    public OrderEventConsumers(OrderService service) { this.service = service; }

    @KafkaHandler
    public void handleReserved(@Payload InventoryReserved evt) {
        service.onInventoryReserved(evt);
    }

    @KafkaHandler
    public void handleRejected(@Payload InventoryRejected evt) {
        service.onInventoryRejected(evt);
    }
}
