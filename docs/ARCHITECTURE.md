cat <<'EOF' > docs/ARCHITECTURE.md
# Architecture

## Architecture Style
ShopScale uses a **Modular Monolith** architecture: a single deployable Spring Boot application organized into domain-focused packages (`com.shopscale.<module>`).

## Current Components
- `ShopScaleApplication`: Application entry point (`@SpringBootApplication`), boots the Spring IoC container and embedded Tomcat server on port `8080`.
- `application.yml`: Externalized application configuration.

## Request Lifecycle (Baseline)
`Client HTTP Request` → `Embedded Tomcat` → `Spring DispatcherServlet` → (Controllers/Services/Repositories to be added in Phase 1+)
EOF