# Architecture Decision Records (ADR)

## ADR-001: Modular Monolith Architecture
- **Decision:** Build ShopScale as a modular monolith before considering microservices.
- **Context:** Learning core backend engineering (transactions, concurrency, caching, messaging) without distributed infrastructure overhead.
- **Alternatives Considered:** Microservices from day one.
- **Reason for Selection:** Simpler local development, ACID transactions within one database, and clear package boundaries that allow future extraction if needed.
- **Consequences:** All modules share one process and deployment unit initially.

## ADR-002: Java 21 Target on Spring Boot 3.4.5
- **Decision:** Target Java 21 LTS bytecode with Spring Boot 3.4.5.
- **Context:** Local environment has JDK 22 installed.
- **Reason for Selection:** Java 21 is the current LTS supported by Spring Boot 3.4.x and aligns with our future Docker runtime (`eclipse-temurin:21-jre`).
- **Consequences:** Avoids unnecessary local JDK downgrade while keeping production LTS compatibility.

## ADR-003: Phase 1 Persistence & API Boundary Choices
- **Decision:** Use `BigDecimal` (`NUMERIC(10,2)`) for monetary prices, disable `spring.jpa.open-in-view`, and use Java `record` DTOs instead of exposing `@Entity` classes in controllers.
- **Context:** Building the Product Catalog REST API with PostgreSQL and Spring Data JPA.
- **Alternatives Considered:** `double` for prices; leaving `open-in-view` enabled (Spring default); binding `Product` directly in `@RequestBody`.
- **Reason for Selection:** `BigDecimal` avoids binary floating-point rounding errors; `open-in-view: false` prevents holding DB connections open during JSON serialization; DTOs prevent over-posting and decouple the API contract from the DB schema.
- **Consequences:** Requires explicit DTO-to-entity mapping (`ProductResponse.from`) and ensures all DB queries complete inside `@Transactional` service methods.

## ADR-004: Stateless JWT Authentication & Role-Based Access Control
- **Decision:** Use stateless JWT (`Authorization: Bearer <token>`) signed with HMAC-SHA256 (`jjwt`), BCrypt password hashing, and route-level RBAC (`CUSTOMER` vs `ADMIN`) in `SecurityConfig`.
- **Context:** Protecting admin catalog mutations while keeping the backend horizontally scalable without server-side session state.
- **Alternatives Considered:** Server-side HTTP sessions (`JSESSIONID`), database-backed opaque tokens.
- **Reason for Selection:** Stateless JWTs avoid session storage and DB lookups on every request; BCrypt provides salted one-way hashing. Public `/api/auth/register` always assigns `Role.CUSTOMER`.
- **Consequences:** Role changes in PostgreSQL take effect on the next login (when a new JWT is issued). `/error` is permitted in `SecurityConfig` so Spring Boot's internal error dispatch does not mask `403` responses with `401`.

## ADR-005: Live Server-Side Cart Pricing & Single-Row-Per-Product Modeling
- **Decision:** Do not store `price` in `cart_items`; calculate `subtotal` and `totalAmount` on the server from `Product.getPrice()`, and enforce `UNIQUE(cart_id, product_id)`.
- **Context:** Building the shopping cart module (`Cart`, `CartItem`).
- **Alternatives Considered:** Caching product price in `cart_items` or trusting client-submitted prices.
- **Reason for Selection:** Carts are pre-checkout and must reflect live catalog prices and active status; trusting client prices is a security vulnerability. A unique constraint on `(cart_id, product_id)` prevents duplicate rows.
- **Consequences:** `CartRepository.findByUserEmail` uses `@EntityGraph(attributePaths = {"items", "items.product"})` so `items` and `product` load in one query before the transaction closes (`open-in-view: false`).

## ADR-006: Atomic Conditional SQL Updates for Inventory Concurrency
- **Decision:** Separate `inventories` from `products` and perform stock reservation, release, and deduction using atomic conditional `UPDATE ... WHERE available_quantity >= :quantity` queries in `InventoryRepository`.
- **Context:** Preventing overselling when concurrent requests attempt to buy the last available unit.
- **Alternatives Considered:** Java-side check-then-update (unsafe race condition); pure `@Version` optimistic locking (high retry rate under contention).
- **Reason for Selection:** PostgreSQL acquires a row-level lock for the `UPDATE`, evaluates the condition against the latest committed row, and returns `1` or `0` rows affected in a single round-trip without application-level retries.
- **Consequences:** `InsufficientStockException` maps to `409 Conflict`. `@Modifying(clearAutomatically = true, flushAutomatically = true)` keeps Hibernate's persistence context synchronized.

## ADR-007: Order State Machine, Price Snapshots & Per-User Idempotency Keys
- **Decision:** Enforce legal transitions inside `OrderStatus.canTransitionTo()`, snapshot product fields in `order_items`, sort items by `productId` before reserving stock, and enforce `UNIQUE(user_id, idempotency_key)` on `orders`.
- **Context:** Checkout spans inventory reservation, order creation, and cart clearing under concurrent requests and client retries.
- **Alternatives Considered:** Unchecked status setters; referencing `products.price` dynamically; global `UNIQUE(idempotency_key)`.
- **Reason for Selection:** Prevents invalid lifecycle jumps, preserves historical receipts if product prices change, prevents lock-ordering deadlocks across concurrent multi-item checkouts, and isolates idempotency keys per customer.
- **Consequences:** `IllegalStateException` maps to `409 Conflict`; `POST /api/orders` requires an `Idempotency-Key` header.

## ADR-008: Simulated Payment Lifecycle & Multi-Attempt Order-to-Payment Modeling
- **Decision:** Model `Order` (1) → `Payment` (N) with `UNIQUE(order_id, idempotency_key)`, derive payment `amount` strictly from `order.getTotalAmount()`, and never store card details.
- **Context:** Implementing payment initiation, failure simulation, retries, and refunds.
- **Alternatives Considered:** 1-to-1 `Order`–`Payment` mapping; accepting `amount` in `CreatePaymentRequest`.
- **Reason for Selection:** A 1-to-N relationship preserves an audit trail across failed attempts and retries; server-derived amounts prevent client tampering; omitting card data aligns with PCI-DSS principles.
- **Consequences:** Network retries reuse the same `Idempotency-Key` safely; retrying after a `FAILED` payment uses a new `Idempotency-Key`.

## ADR-009: Testing Pyramid (Mockito Unit Tests + MockMvc Integration Tests)
- **Decision:** Pair fast, isolated Mockito unit tests (`OrderStatusTest`, `ProductServiceTest`, `CartServiceTest`) with full-stack integration tests (`InventoryConcurrencyTest`, `CheckoutFlowIntegrationTest` via `MockMvc` against PostgreSQL).
- **Context:** Verifying business rules quickly while also proving security filters, SQL constraints, transactions, and concurrency locking work end-to-end.
- **Alternatives Considered:** Unit tests only (misses SQL/security bugs); integration tests only (slow feedback loop).
- **Reason for Selection:** Unit tests cover pure business logic in milliseconds; integration tests catch HTTP routing, RBAC, Jackson serialization, and PostgreSQL constraint issues.
- **Consequences:** Integration tests require a running local PostgreSQL instance and explicitly clean up created rows in reverse foreign-key order inside `finally`.

## ADR-010: Explicit Cache-Aside Redis Caching for Product Reads
- **Decision:** Implement explicit cache-aside caching in `ProductCache` using `StringRedisTemplate` + Jackson `ObjectMapper` with a 5-minute TTL on `product:{id}`, evicting on `update`/`delete`, and failing open to PostgreSQL on Redis errors.
- **Context:** Offloading read-heavy product detail lookups from PostgreSQL without risking stale inventory or payment data.
- **Alternatives Considered:** In-memory `HashMap` (not shared across app instances); Spring `@Cacheable` with default JDK serialization; caching `inventories`.
- **Reason for Selection:** Explicit `StringRedisTemplate` stores readable JSON in Redis, keeps TTL/eviction logic visible, avoids JDK serialization boilerplate, and isolates fail-open `try/catch` handling cleanly inside `ProductCache`.
- **Consequences:** `inventories` and `payments` are intentionally never cached. Observed ~0.31s latency reduction on a warm local cache hit vs. miss.

## ADR-011: Async Order Confirmation Notifications via RabbitMQ + DLQ
- **Decision:** Publish `OrderConfirmedEvent` messages to a durable RabbitMQ exchange/queue (`order.events` → `order.confirmed.queue`) with a dead-letter queue (`order.confirmed.dlq`) and JSON serialization. Fail open in `OrderNotificationProducer`.
- **Context:** Decoupling slow/unreliable email notifications from the synchronous `POST /api/payments` response.
- **Alternatives Considered:** Sending notifications synchronously inside `PaymentService`; adding Kafka alongside RabbitMQ.
- **Reason for Selection:** RabbitMQ handles work-queue notifications simply with built-in acknowledgments and DLQ routing. Failing open prevents broker outages from rolling back valid payments.
- **Consequences:** Dual-write gap (DB commit succeeds, RabbitMQ publish fails) is accepted for now and will be addressed conceptually via the Transactional Outbox pattern in Phase 12.

## ADR-012: Actuator Health Checks, Timeouts & Exponential Backoff Retries
- **Decision:** Add `spring-boot-starter-actuator` (`/actuator/health`), set Hikari `connection-timeout: 3000`, enable RabbitMQ listener exponential backoff (`1s`, `2x`, max 3 attempts) with `default-requeue-rejected: false`, and add a catch-all `Exception` handler returning a generic `500`.
- **Context:** Hardening ShopScale against DB, Redis, and RabbitMQ slowdowns/outages without adding heavy extra frameworks.
- **Alternatives Considered:** Adding Resilience4j immediately; infinite message requeues.
- **Reason for Selection:** Built-in Spring Boot controls cover health probing, fail-fast timeouts, safe error masking, and DLQ routing with minimal configuration.
- **Consequences:** `/actuator/health` is public for load-balancer/container probes and reports `db`, `redis`, and `rabbit` status.

## ADR-013: Pagination, Targeted DB Indexes & HikariCP Pool Sizing
- **Decision:** Paginate `GET /api/products` (`page`, `size` capped `1..100`), add indexes `idx_products_active` and `idx_orders_user_created`, and bound HikariCP (`maximum-pool-size: 20`, `minimum-idle: 5`).
- **Context:** Preventing unbounded result sets, full-table scans, and connection exhaustion under load.
- **Alternatives Considered:** Unbounded `List` responses; default HikariCP settings.
- **Reason for Selection:** Pagination protects API/DB memory; indexes speed up active-catalog and per-user order history queries; bounded pools protect PostgreSQL during traffic spikes.
- **Consequences:** `GET /api/products` now returns a Spring Data `Page` JSON object instead of a raw array.

## ADR-014: Multi-Stage Docker Build & Docker Compose Orchestration
- **Decision:** Package ShopScale using a multi-stage `Dockerfile` (`maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`) and run PostgreSQL, Redis, RabbitMQ, and the app together via `docker-compose.yml` with health checks and named volumes.
- **Context:** Providing reproducible local setup and deployment-ready packaging without manual service installation.
- **Alternatives Considered:** Single-stage Docker image containing Maven/source; manual local installs only.
- **Reason for Selection:** Multi-stage builds produce a smaller, safer runtime image; `depends_on` health checks ensure dependencies are ready before the app boots; `.env.example` documents required env vars without committing secrets.
- **Consequences:** Anyone can boot the full stack with `docker compose up --build -d`.
