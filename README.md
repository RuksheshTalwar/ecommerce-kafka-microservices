# Ecommerce Kafka Microservices (Spring Boot, Redis, Best Practices)

This repo is an **interview-ready** reference project showing a clean, event-driven architecture using **Kafka** with Spring Boot 3 (Java 21) and **Redis** for caching/idempotency.

## Services

- **order-service** (8081): REST API to place orders, publishes `OrderPlaced`, reacts to inventory outcomes.
- **inventory-service**: Listens to `OrderPlaced`, reserves stock or rejects, publishes `InventoryReserved` / `InventoryRejected`.
- (Placeholders) **catalog-service**, **payment-service**, **notification-service**, **api-gateway**.

## Tech & Practices

- Spring Boot 3.3, Java 21
- Kafka via `spring-kafka`, JSON events
- Redis (idempotency keys)
- Topic versioning (`*.v1`), consumer groups
- Health & metrics via Actuator
- Hexagonal-ish layering: web -> service -> repo
- Idempotency filter (header `Idempotency-Key`)
- Local dev via Docker Compose (Kafka, ZooKeeper, Kafka UI, Redis)
- Testcontainers skeletons ready

## Quickstart

```bash
# 1) Infra
docker compose up -d

# 2) Build
./mvnw -v # ensure Maven 3.9+
mvn -q -DskipTests install

# 3) Run services (in two shells)
cd order-service && mvn spring-boot:run
cd inventory-service && mvn spring-boot:run
```

Place an order:

```bash
curl -X POST http://localhost:8081/api/orders   -H 'Content-Type: application/json'   -H 'Idempotency-Key: 123e4567'   -d '{
    "customerId": "C-100",
    "items": [
      { "sku": "SKU-APPLE", "quantity": 2, "unitPrice": 10.0 },
      { "sku": "SKU-ORANGE", "quantity": 1, "unitPrice": 8.5 }
    ]
  }'
```

Then retrieve status:
```bash
curl http://localhost:8081/api/orders/{ORDER_ID_FROM_PREV_RESPONSE}
```

Use **Kafka UI** at <http://localhost:8080> to inspect topics:
- `order.events.v1`
- `inventory.events.v1`

## Talking Points (Interview)

- **Choreography Saga**: `OrderPlaced` -> `InventoryReserved`/`InventoryRejected` pattern.
- **Idempotency** with Redis (`Idempotency-Key` header), prevents duplicate order submissions.
- **Topic versioning and headers** (`x-event-type`) for evolvability.
- **At-least-once**: Consumers are idempotent; events carry IDs/correlation for traceability.
- **Partitioning**: keys by `orderId` to preserve order in a saga.
- **Observability**: Actuator ready; can add OpenTelemetry exporter if desired.
- **Testing strategy**: Testcontainers for Kafka/Redis; contract tests for events (e.g., JSON schema); component tests per service.
- **Resilience**: DLQ (not included in skeleton) would be added via error handlers and dead-letter publishing.

## Extend

- Add **payment-service** to listen to `InventoryReserved` and emit `PaymentAuthorized`/`PaymentFailed`.
- Introduce **outbox** pattern with a DB (e.g., Postgres + Debezium) to guarantee atomicity between state and events.
- Add **Redis caching** in catalog-service for hot product reads.
- Add **API Gateway** (Spring Cloud Gateway) + Circuit Breaking with Resilience4j.
