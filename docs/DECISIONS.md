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
