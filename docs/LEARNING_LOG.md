# Learning Log

## Phase 0 — Spring Boot Skeleton
- **Implemented:** Minimal `pom.xml`, `ShopScaleApplication`, `application.yml`, and `ShopScaleApplicationTests`.
- **Concepts Learned:**
  - Modular monolith vs. microservices.
  - Maven `pom.xml` and dependency scopes (`test` vs. compile/runtime).
  - `@SpringBootApplication` (`@Configuration`, `@EnableAutoConfiguration`, `@ComponentScan`) and the Spring IoC container.
  - `@SpringBootTest` smoke testing.

## Phase 1 — Core Backend & Product Catalog
- **Implemented:**
  - PostgreSQL + Spring Data JPA + Bean Validation configuration (`pom.xml`, `application.yml`).
  - Centralized error handling in `com.shopscale.common` (`ApiErrorResponse`, `ResourceNotFoundException`, `DuplicateResourceException`, `GlobalExceptionHandler`).
  - Product Catalog CRUD API in `com.shopscale.product` (`Product`, `ProductRepository`, `CreateProductRequest`, `UpdateProductRequest`, `ProductResponse`, `ProductService`, `ProductController`).
- **Concepts Learned:**
  - Controller → Service → Repository layering and constructor-based Dependency Injection.
  - Why `open-in-view: false` protects the HikariCP connection pool.
  - Why `postgresql` uses `<scope>runtime</scope>` (compile against JDBC/JPA interfaces, load driver at runtime).
  - `@Entity`, `@PrePersist`/`@PreUpdate`, `protected` no-arg constructor for JPA, and `BigDecimal` (`NUMERIC(10,2)`) for exact monetary math.
  - DTOs (`record`s) vs. `@Entity` at the API boundary, `@Valid` + `MethodArgumentNotValidException`, and `@RestControllerAdvice` for consistent `400`/`404`/`409` JSON errors.
- **Interview Questions to Answer:**
  - Why shouldn't you expose JPA `@Entity` classes directly in REST controllers?
  - Why use `BigDecimal` instead of `double` for prices?
  - What does `spring.jpa.open-in-view: false` prevent?

## Phase 2 — Users & Authentication
- **Implemented:**
  - `User` entity (`users` table), `Role` enum (`CUSTOMER`, `ADMIN`), `UserRepository`.
  - `BCryptPasswordEncoder` and stateless `SecurityFilterChain` in `SecurityConfig`.
  - `JwtService`, `AuthService`, `AuthController` (`/api/auth/register`, `/api/auth/login`), and `401` handling in `GlobalExceptionHandler`.
  - `JwtAuthenticationFilter` (`OncePerRequestFilter`) + RBAC rules on `/api/products/**`.
- **Concepts Learned:**
  - Authentication (`401`) vs. Authorization (`403`).
  - One-way salted hashing (BCrypt) vs. two-way encryption, and why `user` is a reserved SQL keyword.
  - JWT structure (`header.payload.signature`) — Base64 payload is readable by anyone, while the signature prevents tampering.
  - Stateless filter chain (`SecurityContextHolder`), and why `/error` must be `permitAll()` in Spring Security 6 so `response.sendError(403)` isn't turned into `401`.
- **Interview Questions to Answer:**
  - Why do you need to re-login after updating a user's role in the database when using stateless JWTs?
  - What is the difference between `401 Unauthorized` and `403 Forbidden`?
  - Why do we return the same error message for unknown email and wrong password?

## Phase 3 — Shopping Cart
- **Implemented:**
  - `Cart` (`carts` table), `CartItem` (`cart_items` table), `CartRepository` with `@EntityGraph`.
  - `AddCartItemRequest`, `UpdateCartItemRequest`, `CartItemResponse`, `CartResponse`, `CartService`, `CartController` (`/api/cart`).
  - `IllegalArgumentException` → `400 Bad Request` handler in `GlobalExceptionHandler`.
- **Concepts Learned:**
  - One-to-One (`User` ↔ `Cart`), One-to-Many (`Cart` ↔ `CartItem`), and Many-to-One (`CartItem` ↔ `Product`) JPA relationships.
  - `FetchType.LAZY` and `@EntityGraph` to avoid N+1 queries and `LazyInitializationException` with `open-in-view: false`.
  - `orphanRemoval = true` for automatic `DELETE` when removing child entities from a collection.
  - Preventing IDOR by reading user identity from `Authentication` (JWT) and calculating prices strictly on the server.
- **Interview Questions to Answer:**
  - Why shouldn't `cart_items` store a snapshot of the product price, whereas `order_items` should?
  - What does `orphanRemoval = true` do in JPA?
  - How does `Authentication` in a controller method prevent IDOR?

## Phase 4 — Inventory Management (Concurrency & Locking)
- **Implemented:**
  - `Inventory` (`inventories` table with `@Version` and `CHECK` constraints), `InventoryRepository`, `InventoryService`, `InventoryController`.
  - Atomic conditional `UPDATE` queries (`reserveStock`, `releaseStock`, `deductReservedStock`) and `InsufficientStockException` (`409 Conflict`).
  - `InventoryConcurrencyTest` using `ExecutorService` + `CountDownLatch` with 10 concurrent threads.
- **Concepts Learned:**
  - TOCTOU race conditions in naive read-then-write Java checks vs. atomic database `UPDATE ... WHERE`.
  - `availableQuantity` vs. `reservedQuantity` lifecycle.
  - Why `InventoryService.reserveStock` is an internal module method, not a public endpoint.
  - Why `@Transactional` on a multi-threaded test hides uncommitted setup rows from worker threads.
- **Interview Questions to Answer:**
  - Why does `if (stock >= qty)` in Java fail under concurrency, and how does PostgreSQL's `UPDATE ... WHERE` solve it?
  - When would you choose pessimistic locking (`SELECT ... FOR UPDATE`) vs. optimistic locking (`@Version`) vs. atomic conditional `UPDATE`?
  - Why separate `inventories` from `products`?

## Phase 5 — Order Management (State Machine & Idempotency)
- **Implemented:**
  - `OrderStatus` state machine (`canTransitionTo`), `Order` (`orders`), `OrderItem` (`order_items`), `OrderRepository`.
  - `OrderService` & `OrderController` (`/api/orders`, `/cancel`, `/status`), plus `IllegalStateException` → `409 Conflict` in `GlobalExceptionHandler`.
- **Concepts Learned:**
  - Idempotency keys scoped per user (`UNIQUE(user_id, idempotency_key)`) to safely handle network retries.
  - Lock-ordering (`sorted(Comparator.comparing(productId))`) to prevent database deadlocks during multi-item checkout.
  - Immutable `OrderItem` snapshots vs. live `CartItem` pricing.
  - Transactional rollback across `inventories`, `orders`, and `carts` when any item lacks stock.
- **Interview Questions to Answer:**
  - How does an `Idempotency-Key` prevent duplicate orders when a client retries a timed-out request?
  - Why do we sort items by `productId` before calling `reserveStock`?
  - Why does `OrderItem` snapshot `unitPrice` while `CartItem` does not?

## Phase 6 — Payment Simulation
- **Implemented:**
  - `PaymentStatus`, `Payment` (`payments` table with `UNIQUE(order_id, idempotency_key)`), `PaymentRepository`.
  - `CreatePaymentRequest`, `PaymentResponse`, `PaymentService`, `PaymentController` (`/api/payments`, `/{id}/refund`, `/order/{orderId}`).
- **Concepts Learned:**
  - Why `Order` (1) → `Payment` (N) supports payment retries and audit history.
  - PCI-DSS principle: never store raw card numbers/CVVs.
  - Server-derived payment amounts and idempotent retry safety vs. retrying a failed payment with a new key.
  - Keeping `Payment`, `Order`, and `Inventory` consistent inside one `@Transactional` boundary.
- **Interview Questions to Answer:**
  - Why didn't we accept `amount` in `CreatePaymentRequest`?
  - What is the difference between retrying a timed-out request (same `Idempotency-Key`) and retrying a failed payment (new `Idempotency-Key`)?
  - How does a real payment gateway (webhooks + async network timeouts) differ from our in-DB simulation?

## Phase 7 — Testing and Code Quality
- **Implemented:**
  - Unit tests: `OrderStatusTest`, `ProductServiceTest`, `CartServiceTest` (JUnit 5 + Mockito).
  - Full-stack HTTP integration test: `CheckoutFlowIntegrationTest` (`@SpringBootTest` + `@AutoConfigureMockMvc`).
  - Existing concurrency integration test: `InventoryConcurrencyTest`.
- **Concepts Learned:**
  - The testing pyramid: fast isolated unit tests (`@Mock` / `@InjectMocks`) vs. end-to-end integration tests (`MockMvc` + real PostgreSQL).
  - Reverse foreign-key cleanup order (`payments` → `orders` → `carts` → `inventories` → `products` → `users`) to keep tests repeatable without leaving orphan data.
  - What `MockMvc` catches that Mockito cannot (Spring Security rules, JWT filter, HTTP headers/status codes, JSON serialization, real SQL).
- **Interview Questions to Answer:**
  - When would you write a Mockito unit test vs. a `@SpringBootTest` + `MockMvc` integration test?
  - Why do integration tests delete child tables before parent tables in cleanup?
  - What is the risk of relying purely on code coverage percentage instead of testing real business behavior?

## Phase 8 — Redis and Caching
- **Implemented:**
  - `spring-boot-starter-data-redis` and `spring.data.redis` config (`timeout: 2s`) in `pom.xml` and `application.yml`.
  - `ProductCache` (`get`, `put`, `evict`, 5-minute TTL, fail-open fallback) wired into `ProductService` (`getById`, `update`, `delete`).
  - Updated `ProductServiceTest` with `@Mock ProductCache`.
- **Concepts Learned:**
  - Cache-aside (lazy loading) pattern: check Redis → miss hits PostgreSQL → populate Redis with TTL → evict on write.
  - Why a shared Redis server beats an in-memory `HashMap` across multiple app instances.
  - Why `inventories` and `payments` must not be cached blindly.
  - Fail-open resilience (graceful degradation to PostgreSQL if Redis fails) and cache stampede basics.
- **Interview Questions to Answer:**
  - Walk through what happens on a cache miss, cache hit, and product update in cache-aside.
  - Why should a Redis outage slow down reads instead of returning `500`?
  - What is a cache stampede, and how do teams prevent it?

## Phase 9 — Asynchronous Processing (RabbitMQ)
- **Implemented:**
  - `spring-boot-starter-amqp` and `spring.rabbitmq` config (`connection-timeout: 2s`).
  - `OrderConfirmedEvent`, `RabbitConfig` (durable exchange, queue, DLQ, JSON converter), `OrderNotificationProducer` (fail-open), `OrderNotificationConsumer` (`@RabbitListener`).
  - Wired into `PaymentService.processPayment` when payment succeeds.
- **Concepts Learned:**
  - Sync vs. async processing: faster API responses and failure isolation.
  - Producer → Exchange → Queue → Consumer flow and Dead-Letter Queues (DLQ).
  - Why broker publish failures should not roll back a succeeded payment.
- **Interview Questions to Answer:**
  - What is a Dead-Letter Queue (DLQ) and why is it needed?
  - What happens if PostgreSQL commits a payment but RabbitMQ is down when publishing? (Transactional Outbox)

## Phase 10 — Fault Tolerance and Reliability
- **Implemented:**
  - `spring-boot-starter-actuator` exposing `/actuator/health` (public in `SecurityConfig`).
  - Hikari `connection-timeout: 3000` and RabbitMQ listener exponential backoff (`1s`, `2x`, 3 attempts, `default-requeue-rejected: false`).
  - Catch-all `Exception` handler in `GlobalExceptionHandler` returning safe `500` JSON (no stack traces leaked).
- **Concepts Learned:**
  - Timeouts (fail fast instead of blocking all threads), exponential backoff (avoiding retry storms), and DLQ routing for poison messages.
  - Health checks for PostgreSQL, Redis, and RabbitMQ.
- **Interview Questions to Answer:**
  - Why use exponential backoff instead of immediate retries?
  - What happens to a message with `default-requeue-rejected: false` after max retries?

## Phase 11 — Performance and Scalability (k6)
- **Implemented:**
  - Pagination on `GET /api/products` (`size` clamped `1..100`).
  - Indexes `idx_products_active` on `products(active)` and `idx_orders_user_created` on `orders(user_id, created_at)`.
  - HikariCP sizing (`maximum-pool-size: 20`, `minimum-idle: 5`).
  - k6 load test script at `loadtest/product.js` (up to 100 VUs, 2m10s over 5 stages).
- **Concepts Learned:**
  - Why unbounded `SELECT *` endpoints fail at scale and why `size` must be capped.
  - Reading k6 metrics: RPS, avg vs. p50/p95/p99 tail latency, and error rate.
- **Interview Questions to Answer:**
  - Why is p95/p99 latency more useful than average latency?
  - Why do local `k6` benchmarks look much faster than real production traffic?

## Phase 12 — Distributed Systems and HLD
- **Implemented:** Updated `docs/ARCHITECTURE.md` with the real modular monolith diagram and HLD evolution guide (no premature microservice split).
- **Concepts Learned:**
  - Modular monolith vs. microservices and which modules extract first (`notification`, `product`, `payment`).
  - CAP theorem (CP for inventory/payments vs. AP for cached catalog).
  - Saga pattern with compensating transactions when transactions span multiple databases.
  - Transactional Outbox pattern to solve the DB + RabbitMQ dual-write gap.
- **Interview Questions to Answer:**
  - What problem does the Transactional Outbox pattern solve?
  - Why is a Saga needed instead of a single `@Transactional` method in microservices?

## Phase 13 — Docker and Deployment Readiness
- **Implemented:** Multi-stage `Dockerfile`, `.dockerignore`, `.env.example`, and `docker-compose.yml` (`postgres`, `redis`, `rabbitmq`, `app` with health checks and persistent volume).
- **Concepts Learned:**
  - Multi-stage Docker builds (smaller runtime images without build tools/source).
  - Container networking by service name, persistent volumes, health checks, and env-based secrets.
- **Interview Questions to Answer:**
  - Why use a multi-stage `Dockerfile` instead of shipping Maven inside the runtime image?
  - Why do we mount a named volume for PostgreSQL data in `docker-compose.yml`?
