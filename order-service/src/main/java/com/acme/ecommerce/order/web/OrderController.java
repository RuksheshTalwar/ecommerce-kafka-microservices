package com.acme.ecommerce.order.web;

import com.acme.ecommerce.order.domain.Order;
import com.acme.ecommerce.order.service.InMemoryOrderRepository;
import com.acme.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    private final InMemoryOrderRepository repo;

    public OrderController(OrderService service, InMemoryOrderRepository repo) { this.service = service; this.repo = repo; }

    public record CreateOrderRequest(
            @NotBlank String customerId,
            @NotEmpty List<Item> items
    ) {
        public record Item(@NotBlank String sku, @Positive int quantity, @Positive double unitPrice) {}
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody @Valid CreateOrderRequest req) {
        String id = service.placeOrder(req.customerId(),
                req.items().stream().map(i -> new Order.Item(i.sku(), i.quantity(), i.unitPrice())).toList());
        return ResponseEntity.accepted().body(java.util.Map.of("orderId", id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable String id){
        Order order = repo.get(id);
        if (order == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(java.util.Map.of(
                "id", order.getId(),
                "status", order.getStatus().name(),
                "total", order.getTotal(),
                "createdAt", order.getCreatedAt().toString()
        ));
    }

    @GetMapping
    public List<Order> all(){ return repo.all().stream().toList(); }
}
