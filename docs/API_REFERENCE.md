# API Reference

Base URL: `http://localhost:8080`

## Products (`/api/products`)

All endpoints are currently public (authentication will be added in Phase 2).

### 1. Create Product
- **Method & Path:** `POST /api/products`
- **Status:** `201 Created`
- **Request Body (`CreateProductRequest`):**
  ```json
  {
    "name": "Mechanical Keyboard",
    "sku": "KB-001",
    "description": "Tactile 75%",
    "price": 129.99
  }
  ```
  - `name`: required, max 150 chars
  - `sku`: required, unique, max 64 chars
  - `description`: optional, max 1000 chars
  - `price`: required, positive number (`> 0`)
- **Response (`ProductResponse`):**
  ```json
  {
    "id": 1,
    "name": "Mechanical Keyboard",
    "sku": "KB-001",
    "description": "Tactile 75%",
    "price": 129.99,
    "active": true,
    "createdAt": "2026-12-21T06:30:00Z",
    "updatedAt": "2026-12-21T06:30:00Z"
  }
  ```

### 2. List Active Products
- **Method & Path:** `GET /api/products`
- **Status:** `200 OK`
- **Response:** JSON array of `ProductResponse` objects where `active = true`.

### 3. Get Product by ID
- **Method & Path:** `GET /api/products/{id}`
- **Status:** `200 OK`
- **Response:** `ProductResponse`

### 4. Update Product
- **Method & Path:** `PUT /api/products/{id}`
- **Status:** `200 OK`
- **Request Body (`UpdateProductRequest`):**
  ```json
  {
    "name": "Mechanical Keyboard Pro",
    "description": "Tactile 75%",
    "price": 149.99,
    "active": true
  }
  ```
- **Response:** Updated `ProductResponse`

### 5. Delete Product
- **Method & Path:** `DELETE /api/products/{id}`
- **Status:** `204 No Content`

---

## Error Responses (`ApiErrorResponse`)

Handled centrally by `GlobalExceptionHandler` (`@RestControllerAdvice`):

- **`400 Bad Request`** — Bean Validation failure (`MethodArgumentNotValidException`), includes `validationErrors` map:
  ```json
  {
    "timestamp": "2026-12-21T06:30:00Z",
    "status": 400,
    "error": "Bad Request",
    "message": "Validation failed",
    "path": "/api/products",
    "validationErrors": {
      "name": "Product name is required",
      "price": "Price must be greater than zero"
    }
  }
  ```
- **`404 Not Found`** — `ResourceNotFoundException` (e.g., unknown product ID).
- **`409 Conflict`** — `DuplicateResourceException` (e.g., duplicate `sku`).
