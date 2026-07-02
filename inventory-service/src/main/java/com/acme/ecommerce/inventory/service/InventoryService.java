package com.acme.ecommerce.inventory.service;

import com.acme.ecommerce.common.events.InventoryRejected;
import com.acme.ecommerce.common.events.InventoryReserved;
import com.acme.ecommerce.common.events.OrderPlaced;
import com.acme.ecommerce.common.events.Topics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InventoryService {

    private final KafkaTemplate<String, Object> kafka;
    private final Map<String, Integer> stock = new ConcurrentHashMap<>();

    public InventoryService(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
        // seed some stock
        stock.put("SKU-APPLE", 100);
        stock.put("SKU-ORANGE", 50);
        stock.put("SKU-BANANA", 0);
    }

    @KafkaListener(id = "inventory-consumer", topics = Topics.ORDER_EVENTS, groupId = "inventory-service", containerFactory = "multiTypeKafkaFactory")
    public void onOrderPlaced(@Payload OrderPlaced evt) {
        List<String> missing = new ArrayList<>();
        for (var item : evt.items()) {
            int have = stock.getOrDefault(item.sku(), 0);
            if (have < item.quantity()) missing.add(item.sku());
        }
        if (missing.isEmpty()) {
            // reserve
            evt.items().forEach(i -> stock.computeIfPresent(i.sku(), (k,v) -> v - i.quantity()));
            InventoryReserved reserved = new InventoryReserved(evt.orderId(),
                    evt.items().stream().map(i -> new InventoryReserved.ReservedItem(i.sku(), i.quantity())).toList());
            var msg = MessageBuilder.withPayload(reserved)
                    .setHeader(KafkaHeaders.TOPIC, Topics.INVENTORY_EVENTS)
                    .setHeader("x-event-type", "InventoryReserved")
                    .build();
            kafka.send(msg);
        } else {
            InventoryRejected rej = new InventoryRejected(evt.orderId(), "Out of stock", missing);
            var msg = MessageBuilder.withPayload(rej)
                    .setHeader(KafkaHeaders.TOPIC, Topics.INVENTORY_EVENTS)
                    .setHeader("x-event-type", "InventoryRejected")
                    .build();
            kafka.send(msg);
        }
    }
}
