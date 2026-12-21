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
