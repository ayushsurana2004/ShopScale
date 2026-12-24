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
