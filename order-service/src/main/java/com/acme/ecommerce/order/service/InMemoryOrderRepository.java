package com.acme.ecommerce.order.service;

import com.acme.ecommerce.order.domain.Order;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryOrderRepository {
    private final Map<String, Order> store = new ConcurrentHashMap<>();
    public void save(Order order){ store.put(order.getId(), order); }
    public Order get(String id){ return store.get(id); }
    public Collection<Order> all(){ return store.values(); }
}
