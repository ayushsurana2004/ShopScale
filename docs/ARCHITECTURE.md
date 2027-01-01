# Architecture

## Architecture Style
ShopScale is a **Modular Monolith**: a single Spring Boot application organized by business domain (`com.shopscale.<module>`), running against PostgreSQL, Redis, and RabbitMQ.

## High-Level System Diagram
```text
Client (curl / Postman / k6)
   │
   ▼
Spring Boot Modular Monolith (port 8080)
  ├── config/       (SecurityConfig, JwtAuthenticationFilter)
  ├── common/       (GlobalExceptionHandler, ApiErrorResponse, domain exceptions)
  ├── user/         (auth, BCrypt, JWT)
  ├── product/      (catalog CRUD, pagination, ProductCache)
  ├── cart/         (server-side live pricing)
  ├── inventory/    (atomic SQL reserve / release / deduct)
  ├── order/        (state machine, snapshots, idempotency)
  ├── payment/      (simulated payment, retry safety, refunds)
  └── notification/ (RabbitMQ producer, consumer, DLQ)
   │          │            │
   ▼          ▼            ▼
PostgreSQL   Redis      RabbitMQ
(port 5432) (port 6379) (port 5672)
```

## Request Lifecycle
`HTTP Request` → `JwtAuthenticationFilter` (parses `Bearer` JWT into `SecurityContextHolder`) → `SecurityConfig` (RBAC check) → `Controller` (`@Valid`) → `Service` (`@Transactional`) → `Repository` / `ProductCache` / `OrderNotificationProducer` → `Response` (or `GlobalExceptionHandler` JSON error).

## Phase 12 — Distributed Systems Evolution (HLD Case Study)

### 1. When to Extract Microservices
Keep the modular monolith until a module genuinely needs independent scaling, deployment, or team ownership:
- **First candidates to extract:** `notification` (already async via RabbitMQ), `product` (read-heavy, cached), or `payment` (strict compliance isolation).
- **Hardest to split:** `order` + `inventory` (currently share one PostgreSQL ACID transaction).

### 2. Database per Service & Consistency
Once split into separate services with separate databases, you lose single-DB ACID transactions:
- **Strong Consistency:** Inventory deduction and payment recording cannot show conflicting totals (choose **CP** under CAP).
- **Eventual Consistency:** Order confirmation emails and product cache updates can lag briefly (choose **AP** under CAP).

### 3. CAP Theorem (During a Network Partition)
When two services/nodes cannot talk (**P**), a system must choose between:
- **C (Consistency):** Reject or block requests so no stale/oversold data is served (e.g., inventory checkout).
- **A (Availability):** Keep serving possibly stale data (e.g., Redis-cached product catalog).

### 4. Saga Pattern & Compensating Transactions
When `order`, `inventory`, and `payment` are separate services, a checkout spans multiple databases:
- **Step 1:** Order Service creates order (`PAYMENT_PENDING`).
- **Step 2:** Inventory Service reserves stock.
- **Step 3:** Payment Service charges customer.
- If Step 3 **fails**, run a **compensating transaction** (undo step): Inventory releases reserved stock, Order marks `PAYMENT_FAILED`.

### 5. Transactional Outbox Pattern
Solves the **dual-write problem** (DB commits payment, then RabbitMQ crashes before `OrderConfirmedEvent` is published):
1. Write the payment update **and** an `outbox` event row inside the **same PostgreSQL transaction**.
2. A background worker reads unpublished rows from `outbox`, publishes them to RabbitMQ, and marks them sent.
3. Consumers stay **idempotent** (safe if a message is delivered more than once — *at-least-once delivery*).
