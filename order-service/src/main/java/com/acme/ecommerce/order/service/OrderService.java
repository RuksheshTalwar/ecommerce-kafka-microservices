package com.acme.ecommerce.order.service;

import com.acme.ecommerce.common.events.InventoryRejected;
import com.acme.ecommerce.common.events.InventoryReserved;
import com.acme.ecommerce.common.events.OrderPlaced;
import com.acme.ecommerce.common.events.Topics;
import com.acme.ecommerce.order.domain.Order;
import com.acme.ecommerce.order.domain.OrderStatus;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class OrderService {

    private final InMemoryOrderRepository repo;
    private final KafkaTemplate<String, Object> kafka;

    public OrderService(InMemoryOrderRepository repo, KafkaTemplate<String, Object> kafka) {
        this.repo = repo;
        this.kafka = kafka;
    }

    @Transactional
    public String placeOrder(String customerId, java.util.List<Order.Item> items) {
        String id = UUID.randomUUID().toString();
        double total = items.stream().mapToDouble(i -> i.quantity() * i.unitPrice()).sum();
        Order order = new Order(id, customerId, items, total);
        repo.save(order);

        OrderPlaced evt = new OrderPlaced(id, customerId,
                items.stream().map(i -> new OrderPlaced.OrderItem(i.sku(), i.quantity(), i.unitPrice())).toList(),
                total);

        var msg = MessageBuilder.withPayload(evt)
                .setHeader(KafkaHeaders.TOPIC, Topics.ORDER_EVENTS)
                .setHeader("x-event-type", "OrderPlaced")
                .build();

        kafka.send(msg);
        return id;
    }

    public void onInventoryReserved(InventoryReserved evt) {
        Order order = repo.get(evt.orderId());
        if (order != null) order.setStatus(OrderStatus.RESERVED);
    }

    public void onInventoryRejected(InventoryRejected evt) {
        Order order = repo.get(evt.orderId());
        if (order != null) order.setStatus(OrderStatus.REJECTED);
    }
}
