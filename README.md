# ShopScale

A production-style e-commerce backend built as a **Spring Boot Modular Monolith** (Java 21, PostgreSQL, Redis, RabbitMQ, Docker).

## Features
- **Product Catalog (`/api/products`):** CRUD, pagination (`page`, `size` capped at 100), DB indexing, and Redis cache-aside caching with invalidation and fail-open fallback.
- **Auth & RBAC (`/api/auth`):** BCrypt password hashing, stateless JWT authentication, and `CUSTOMER` vs `ADMIN` access control.
- **Shopping Cart (`/api/cart`):** Server-side live pricing with `BigDecimal` and one-row-per-product modeling.
- **Inventory (`/api/inventory`):** Separate `inventories` table with `CHECK` constraints, `@Version`, and atomic conditional SQL updates preventing overselling under concurrent load.
- **Orders (`/api/orders`):** `OrderStatus` state machine, immutable `OrderItem` price snapshots, deadlock-safe lock ordering, and per-user `Idempotency-Key` support.
- **Payments (`/api/payments`):** Simulated payment lifecycle (`SUCCEEDED`, `FAILED`, `REFUNDED`), multi-attempt history, idempotent retry safety, and zero card data storage.
- **Async Notifications:** RabbitMQ producer/consumer for order confirmations with exponential backoff retries (`1s → 2s → 4s`) and a Dead-Letter Queue (`order.confirmed.dlq`).
- **Observability & Resilience:** `/actuator/health` (DB, Redis, RabbitMQ), HikariCP timeouts & pool sizing, and safe global JSON error handling.

## Quick Start (Docker Compose)
```bash
docker compose up --build -d
curl -s http://localhost:8080/actuator/health
```
Copy `.env.example` to `.env` to override default credentials/secrets (never commit `.env`).

Stop the stack:
```bash
docker compose down
```

## Running Tests & Load Tests
```bash
mvn test
k6 run loadtest/product.js
```

## Documentation
- [Project Plan](docs/PROJECT_PLAN.md)
- [Architecture & HLD](docs/ARCHITECTURE.md)
- [Database Schema](docs/DATABASE.md)
- [API Reference](docs/API_REFERENCE.md)
- [Architecture Decisions (ADRs)](docs/DECISIONS.md)
- [Engineering Notes & k6 Results](docs/ENGINEERING_NOTES.md)
- [Learning Log](docs/LEARNING_LOG.md)
