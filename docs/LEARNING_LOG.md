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
