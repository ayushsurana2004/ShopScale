# API Reference

Base URL: `http://localhost:8080`

## Authentication (`/api/auth`)

### 1. Register User
- **Method & Path:** `POST /api/auth/register`
- **Auth:** Public
- **Status:** `201 Created`
- **Request Body (`RegisterRequest`):**
  ```json
  {
    "name": "Ayush",
    "email": "ayush@example.com",
    "password": "password123"
  }
  ```
  - `name`: required, max 100 chars
  - `email`: required, valid email, unique, max 150 chars
  - `password`: required, 8–72 chars
- **Response (`AuthResponse`):**
  ```json
  {
    "token": "<jwt>",
    "tokenType": "Bearer",
    "userId": 1,
    "name": "Ayush",
    "email": "ayush@example.com",
    "role": "CUSTOMER"
  }
  ```

### 2. Login
- **Method & Path:** `POST /api/auth/login`
- **Auth:** Public
- **Status:** `200 OK` (or `401 Unauthorized` on invalid email/password)
- **Request Body (`LoginRequest`):**
  ```json
  {
    "email": "ayush@example.com",
    "password": "password123"
  }
  ```
- **Response:** `AuthResponse`

---

## Products (`/api/products`)

- `GET /api/products` and `GET /api/products/{id}` are **public**.
- `POST`, `PUT`, and `DELETE` on `/api/products/**` require `Authorization: Bearer <token>` with role **`ADMIN`** (`401` if unauthenticated, `403` if `CUSTOMER`).

---

## Shopping Cart (`/api/cart`)

All endpoints require `Authorization: Bearer <token>` (`401` if unauthenticated). The user is identified from the JWT.

### 1. Get Cart
- **Method & Path:** `GET /api/cart`
- **Status:** `200 OK`
- **Response (`CartResponse`):**
  ```json
  {
    "cartId": 1,
    "items": [
      {
        "productId": 2,
        "productName": "Mechanical Keyboard",
        "sku": "KB-100",
        "unitPrice": 129.99,
        "quantity": 2,
        "subtotal": 259.98
      }
    ],
    "totalItems": 2,
    "totalAmount": 259.98
  }
  ```

### 2. Add Item to Cart
- **Method & Path:** `POST /api/cart/items`
- **Status:** `200 OK` (or `404` if product missing, `400` if product inactive or invalid quantity)
- **Request Body (`AddCartItemRequest`):** `{ "productId": 2, "quantity": 2 }`
- **Response:** Updated `CartResponse`

### 3. Update Item Quantity
- **Method & Path:** `PUT /api/cart/items/{productId}`
- **Status:** `200 OK`
- **Request Body (`UpdateCartItemRequest`):** `{ "quantity": 3 }`
- **Response:** Updated `CartResponse`

### 4. Remove Item from Cart
- **Method & Path:** `DELETE /api/cart/items/{productId}`
- **Status:** `200 OK`
- **Response:** Updated `CartResponse`

---

## Inventory (`/api/inventory`)

### 1. Get Stock by Product ID
- **Method & Path:** `GET /api/inventory/{productId}`
- **Auth:** Public
- **Status:** `200 OK` (or `404` if inventory record does not exist)
- **Response (`InventoryResponse`):**
  ```json
  {
    "productId": 2,
    "availableQuantity": 10,
    "reservedQuantity": 0,
    "updatedAt": "2026-12-29T05:00:00Z"
  }
  ```

### 2. Set Stock (Restock / Initialize)
- **Method & Path:** `PUT /api/inventory/{productId}`
- **Auth:** `ADMIN` role required (`401` if unauthenticated, `403` if `CUSTOMER`)
- **Status:** `200 OK`
- **Request Body (`SetStockRequest`):** `{ "availableQuantity": 10 }` (`>= 0`)
- **Response:** `InventoryResponse`

*(Stock reservation, release, and deduction are internal `InventoryService` operations invoked by `OrderService`, not public HTTP endpoints.)*

---

## Orders (`/api/orders`)

All endpoints require `Authorization: Bearer <token>` (`401` if unauthenticated).

### 1. Create Order (Checkout Cart)
- **Method & Path:** `POST /api/orders`
- **Headers:** `Idempotency-Key: <unique-key>` (required)
- **Status:** `201 Created` (retrying with the same `Idempotency-Key` returns the existing order without duplicating stock reservation)
- **Errors:** `400` if cart is empty or `Idempotency-Key` missing; `409` if insufficient stock.

### 2. List My Orders
- **Method & Path:** `GET /api/orders`
- **Status:** `200 OK`
- **Response:** JSON array of `OrderResponse` ordered newest first.

### 3. Get Order by ID
- **Method & Path:** `GET /api/orders/{id}`
- **Status:** `200 OK` (`404` if not found or owned by another user)

### 4. Cancel Order
- **Method & Path:** `POST /api/orders/{id}/cancel`
- **Status:** `200 OK` (`409` if invalid transition such as `SHIPPED`/`DELIVERED`/`CANCELLED`)
- **Behavior:** Releases reserved stock back to `availableQuantity` when cancelled from a pre-confirmed state.

### 5. Update Order Status (`ADMIN`)
- **Method & Path:** `PATCH /api/orders/{id}/status`
- **Auth:** `ADMIN` role required (`403` for `CUSTOMER`)
- **Request Body (`UpdateOrderStatusRequest`):** `{ "status": "CONFIRMED" }`
- **Status:** `200 OK` (`409` if invalid state transition)

---

## Payments (`/api/payments`)

All endpoints require `Authorization: Bearer <token>` (`401` if unauthenticated).

### 1. Process Payment (Simulated)
- **Method & Path:** `POST /api/payments`
- **Headers:** `Idempotency-Key: <unique-key>` (required)
- **Request Body (`CreatePaymentRequest`):**
  ```json
  {
    "orderId": 2,
    "simulateFailure": false,
    "failureReason": "Optional reason when simulateFailure is true"
  }
  ```
- **Status:** `201 Created` (idempotent replay returns the existing `PaymentResponse`)
- **Behavior:**
  - `simulateFailure = false` → `Payment` = `SUCCEEDED`, `Order` = `CONFIRMED`, deducts reserved inventory.
  - `simulateFailure = true` → `Payment` = `FAILED`, `Order` = `PAYMENT_FAILED`, keeps stock reserved for retry/cancellation.

### 2. Refund Payment
- **Method & Path:** `POST /api/payments/{id}/refund`
- **Status:** `200 OK` (`409 Conflict` if payment is not `SUCCEEDED`)
- **Behavior:** Marks `Payment` = `REFUNDED` and `Order` = `REFUNDED`.

### 3. Get Payments for Order
- **Method & Path:** `GET /api/payments/order/{orderId}`
- **Status:** `200 OK` (newest attempt first)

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
