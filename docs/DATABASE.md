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
