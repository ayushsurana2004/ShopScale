# Database Schema

Database: **PostgreSQL** (`shopscale`), managed via Spring Data JPA / Hibernate (`ddl-auto: update`).

## Tables

### `products`
Stores the product catalog.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `name` | `VARCHAR(150)` | `NOT NULL` | Product display name |
| `sku` | `VARCHAR(64)` | `NOT NULL`, `UNIQUE` | Stock Keeping Unit |
| `description` | `VARCHAR(1000)` | Nullable | Optional product description |
| `price` | `NUMERIC(10,2)` | `NOT NULL` | Exact base-10 monetary price (`BigDecimal`) |
| `active` | `BOOLEAN` | `NOT NULL` | Catalog visibility flag (default `true`) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Set on insert (`@PrePersist`) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Updated on insert/update (`@PrePersist` / `@PreUpdate`) |

### Indexes & Constraints
- Primary key index on `products(id)`.
- Unique constraint/index on `products(sku)`.

---

### `users`
Stores registered user accounts and roles.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `name` | `VARCHAR(100)` | `NOT NULL` | User display name |
| `email` | `VARCHAR(150)` | `NOT NULL`, `UNIQUE` | Normalized lowercase email |
| `password_hash` | `VARCHAR(100)` | `NOT NULL` | BCrypt salted hash (never plaintext) |
| `role` | `VARCHAR(20)` | `NOT NULL` | `CUSTOMER` or `ADMIN` (`@Enumerated(EnumType.STRING)`) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Set on insert (`@PrePersist`) |

### Indexes & Constraints (`users`)
- Primary key index on `users(id)`.
- Unique constraint/index on `users(email)`.

---

### `carts`
Stores one shopping cart per user.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `user_id` | `BIGINT` | `NOT NULL`, `UNIQUE`, `FK -> users(id)` | One-to-one owner |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Set on insert (`@PrePersist`) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Updated on insert/update |

### `cart_items`
Stores line items inside a user's cart (prices are always computed live from `products`).

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `cart_id` | `BIGINT` | `NOT NULL`, `FK -> carts(id)` | Parent cart |
| `product_id` | `BIGINT` | `NOT NULL`, `FK -> products(id)` | Referenced product |
| `quantity` | `INTEGER` | `NOT NULL` | Item quantity (`>= 1`) |

### Indexes & Constraints (`carts`, `cart_items`)
- Unique constraint on `carts(user_id)`.
- Unique constraint on `cart_items(cart_id, product_id)` (one row per product per cart).

---

### `inventories`
Stores available and reserved stock per product, separated from `products` to isolate checkout row locks.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `product_id` | `BIGINT` | `NOT NULL`, `UNIQUE`, `FK -> products(id)` | One-to-one with `products` |
| `available_quantity` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | Purchasable stock |
| `reserved_quantity` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | Stock held for in-progress orders |
| `version` | `BIGINT` | `NOT NULL` | Optimistic lock version (`@Version`) |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last update timestamp |

### Indexes & Constraints (`inventories`)
- Unique constraint on `inventories(product_id)`.
- Table `CHECK` constraint: `available_quantity >= 0 AND reserved_quantity >= 0`.

---

### `orders`
Stores customer orders with per-user idempotency keys and lifecycle status.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `user_id` | `BIGINT` | `NOT NULL`, `FK -> users(id)` | Ordering customer |
| `idempotency_key` | `VARCHAR(100)` | `NOT NULL` | Client-supplied key preventing duplicate orders |
| `status` | `VARCHAR(30)` | `NOT NULL` | `OrderStatus` enum (`CREATED`, `CONFIRMED`, `CANCELLED`, etc.) |
| `total_amount` | `NUMERIC(10,2)` | `NOT NULL` | Server-calculated order total |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Order creation timestamp |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last status update timestamp |

### `order_items`
Stores immutable purchase-time snapshots of each ordered product.

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `order_id` | `BIGINT` | `NOT NULL`, `FK -> orders(id)` | Parent order |
| `product_id` | `BIGINT` | `NOT NULL` | Referenced product ID |
| `product_name` | `VARCHAR(150)` | `NOT NULL` | Snapshot of product name |
| `sku` | `VARCHAR(64)` | `NOT NULL` | Snapshot of SKU |
| `unit_price` | `NUMERIC(10,2)` | `NOT NULL` | Snapshot of unit price at purchase |
| `quantity` | `INTEGER` | `NOT NULL` | Purchased quantity |
| `subtotal` | `NUMERIC(10,2)` | `NOT NULL` | `unit_price * quantity` |

### Indexes & Constraints (`orders`, `order_items`)
- Unique constraint on `orders(user_id, idempotency_key)`.

---

### `payments`
Stores payment attempts and refunds for orders (never stores card numbers or CVVs).

| Column | Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `BIGINT` (`BIGSERIAL`) | `PRIMARY KEY` | Auto-generated (`GenerationType.IDENTITY`) |
| `order_id` | `BIGINT` | `NOT NULL`, `FK -> orders(id)` | Allows multiple attempts per order |
| `idempotency_key` | `VARCHAR(100)` | `NOT NULL` | Prevents duplicate charges on retry |
| `amount` | `NUMERIC(10,2)` | `NOT NULL` | Derived server-side from `orders.total_amount` |
| `status` | `VARCHAR(20)` | `NOT NULL` | `INITIATED`, `SUCCEEDED`, `FAILED`, `REFUNDED` |
| `failure_reason` | `VARCHAR(255)` | Nullable | Reason recorded when `FAILED` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | Attempt timestamp |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Last status update timestamp |

### Indexes & Constraints (`payments`)
- Unique constraint on `payments(order_id, idempotency_key)`.
