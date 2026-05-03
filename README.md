# 🛒 E-Commerce Order Management — Spring Boot Application

A production-ready Spring Boot backend for managing customers, products, inventory, and orders
with full business logic, validation, error handling, and test coverage.

---

## Table of Contents
1. [Tech Stack](#tech-stack)
2. [Architecture Overview](#architecture-overview)
3. [Getting Started](#getting-started)
4. [Business Rules](#business-rules)
5. [API Endpoints](#api-endpoints)
6. [Error Handling](#error-handling)
7. [Running Tests](#running-tests)
8. [Database Console](#database-console)

---

## Tech Stack

| Layer        | Technology                       |
|--------------|----------------------------------|
| Framework    | Spring Boot 3.2                  |
| Language     | Java 17                          |
| Persistence  | Spring Data JPA / Hibernate      |
| Database     | H2 (in-memory, dev/test)         |
| Validation   | Jakarta Bean Validation + Custom |
| Build Tool   | Maven                            |
| Testing      | JUnit 5 + Mockito + MockMvc      |
| Utilities    | Lombok                           |

---

## Architecture Overview

```
src/main/java/com/ecommerce/
├── entity/           # JPA entities: Customer, Product, Order, OrderItem, OrderStatus
├── repository/       # Spring Data JPA repositories
├── service/          # Business logic: OrderService, ProductService, CustomerService
├── controller/       # REST controllers: OrderController, ProductController, CustomerController
├── dto/              # Request/Response DTOs and ApiResponse wrapper
├── exception/        # Custom exceptions + GlobalExceptionHandler
├── validation/       # @ValidOrderItems custom constraint
└── config/           # DataInitializer (seeds test data)
```

### Entity Relationships

```
Customer ──< Order ──< OrderItem >── Product
```

- One Customer → many Orders
- One Order → many OrderItems
- One OrderItem → one Product

---

## Getting Started

### Prerequisites
- Java 17+
- Maven 3.6+

### Run the application

```bash
cd ecommerce
mvn spring-boot:run
```

The app starts at **http://localhost:8080**

### Seeded Data
On startup, 2 customers and 8 products are automatically seeded for development/testing.

---

## Business Rules

### 1. Inventory Check
Before placing an order, the system validates that every requested product:
- Exists in the database
- Is marked **active**
- Has **sufficient stock** (`stockQuantity >= requestedQuantity`)

If *any* product fails this check, the entire order is rejected — no partial orders.

### 2. Atomic Stock Deduction
Stock is only deducted **after all validations pass**. This prevents scenarios where
some products are deducted but an error on a later item leaves inventory in an inconsistent state.

### 3. Automatic Discount
| Condition                   | Discount       |
|-----------------------------|----------------|
| Order subtotal > **$1,000** | **10% off**    |
| Order subtotal ≤ $1,000     | No discount    |

Configurable via `application.properties`:
```properties
app.discount.threshold=1000.00
app.discount.percentage=10
```

### 4. Order Cancellation Rules
- Only orders in **PENDING** or **CONFIRMED** status can be cancelled
- Cancelling an order **restores inventory** for all items
- SHIPPED, DELIVERED, and already-CANCELLED orders cannot be cancelled

### 5. Duplicate Product Validation
A single order cannot contain the same `productId` more than once.
Customers should consolidate quantities into a single line item.

---

## API Endpoints

### Base URL: `http://localhost:8080/api/v1`

---

### Orders

#### ▶ Place an Order
```
POST /orders
```

**Request Body:**
```json
{
  "customerId": 1,
  "items": [
    { "productId": 1, "quantity": 2 },
    { "productId": 3, "quantity": 1 }
  ]
}
```

**Success Response (201 Created):**
```json
{
  "success": true,
  "message": "Order placed successfully",
  "data": {
    "orderId": 101,
    "customerId": 1,
    "customerName": "Alice Johnson",
    "items": [
      {
        "orderItemId": 1,
        "productId": 1,
        "productName": "Laptop Pro 15",
        "quantity": 2,
        "unitPrice": 899.99,
        "lineTotal": 1799.98
      }
    ],
    "subtotal": 1799.98,
    "discountAmount": 179.99,
    "totalAmount": 1619.99,
    "discountApplied": true,
    "status": "CONFIRMED",
    "orderDate": "2024-01-15T10:30:00"
  },
  "timestamp": "2024-01-15T10:30:00"
}
```

**Validations:**
- `customerId` → required, positive
- `items` → required, at least 1 item, no duplicate productIds
- `quantity` → 1–100 per item

---

#### ▶ Cancel an Order
```
POST /orders/{orderId}/cancel
```

**Request Body:**
```json
{
  "reason": "Customer changed their mind"
}
```

**Success Response (200 OK):**
```json
{
  "success": true,
  "message": "Order cancelled successfully",
  "data": {
    "orderId": 101,
    "status": "CANCELLED",
    "cancellationReason": "Customer changed their mind",
    "cancelledDate": "2024-01-15T11:00:00"
  }
}
```

---

#### ▶ Get Order by ID
```
GET /orders/{orderId}
```
Returns full order details including all items.

---

#### ▶ List All Orders for a Customer
```
GET /orders/customer/{customerId}
```
Returns all orders for the given customer, most recent first.

**Success Response (200 OK):**
```json
{
  "success": true,
  "message": "Found 3 order(s) for customer 1",
  "data": [ ...array of orders... ]
}
```

---

### Products

| Method   | Endpoint                     | Description                              |
|----------|------------------------------|------------------------------------------|
| `POST`   | `/products`                  | Create a new product                     |
| `GET`    | `/products`                  | List all active products                 |
| `GET`    | `/products/{id}`             | Get a product by ID                      |
| `PATCH`  | `/products/{id}/stock?delta=N` | Adjust stock (+N to add, -N to reduce) |
| `DELETE` | `/products/{id}`             | Deactivate a product (soft delete)       |

**Create Product Request:**
```json
{
  "name": "Mechanical Keyboard",
  "description": "Tactile switches, RGB backlit",
  "price": 129.99,
  "stockQuantity": 50,
  "category": "Electronics"
}
```

---

### Customers

| Method | Endpoint           | Description              |
|--------|--------------------|--------------------------|
| `POST` | `/customers`       | Register a new customer  |
| `GET`  | `/customers`       | List all customers       |
| `GET`  | `/customers/{id}`  | Get a customer by ID     |

**Create Customer Request:**
```json
{
  "name": "Jane Doe",
  "email": "jane@example.com",
  "phone": "+1-555-0199",
  "address": "789 Elm Street, Portland"
}
```

---

## Error Handling

All errors follow a consistent response format:

```json
{
  "success": false,
  "message": "Human-readable error description",
  "data": null,
  "timestamp": "2024-01-15T10:30:00"
}
```

For validation errors, `data` contains a field-level error map:
```json
{
  "success": false,
  "message": "Validation failed",
  "data": {
    "items": "Order must contain at least one item",
    "customerId": "Customer ID is required"
  }
}
```

### HTTP Status Codes

| Scenario                          | Status Code |
|-----------------------------------|-------------|
| Successful order placement        | `201 Created` |
| Successful retrieval/cancellation | `200 OK`    |
| Validation failure                | `400 Bad Request` |
| Resource not found                | `404 Not Found` |
| Duplicate resource (e.g., email)  | `409 Conflict` |
| Insufficient stock                | `409 Conflict` |
| Order cannot be cancelled         | `400 Bad Request` |
| Unexpected server error           | `500 Internal Server Error` |

---

## Running Tests

```bash
# All tests
mvn test

# Unit tests only (fast)
mvn test -Dtest=OrderServiceTest

# Integration tests only
mvn test -Dtest=OrderControllerIntegrationTest

# With coverage report
mvn verify
```

### Test Coverage Summary

| Test Class                        | Type        | Scenarios Covered |
|-----------------------------------|-------------|-------------------|
| `OrderServiceTest`                | Unit        | 12 test cases     |
| `OrderControllerIntegrationTest`  | Integration | 12 test cases     |

**Unit tests cover:**
- Successful order placement
- Discount applied / not applied based on threshold
- Stock deduction after order
- Customer not found
- Product not found
- Inactive product rejection
- Insufficient stock
- Successful cancellation (CONFIRMED, PENDING)
- Cancellation blocked (SHIPPED, CANCELLED)
- Order not found on cancellation
- Empty / customer-not-found order list

**Integration tests additionally verify:**
- Full HTTP request/response cycle
- JSON serialization/deserialization
- Database persistence and stock updates
- Duplicate product ID rejection (custom validator)
- Missing/malformed request body responses

---

## Database Console

Access the H2 web console during development:

**URL:** http://localhost:8080/h2-console

| Field    | Value                                                  |
|----------|--------------------------------------------------------|
| JDBC URL | `jdbc:h2:mem:ecommercedb`                              |
| Username | `sa`                                                   |
| Password | *(leave empty)*                                        |

Useful queries:
```sql
SELECT * FROM CUSTOMERS;
SELECT * FROM PRODUCTS ORDER BY STOCK_QUANTITY;
SELECT * FROM ORDERS ORDER BY ORDER_DATE DESC;
SELECT oi.*, p.NAME as PRODUCT_NAME FROM ORDER_ITEMS oi JOIN PRODUCTS p ON oi.PRODUCT_ID = p.ID;
```

---

## Sample cURL Commands

```bash
# Create a customer
curl -X POST http://localhost:8080/api/v1/customers \
  -H "Content-Type: application/json" \
  -d '{"name":"John Doe","email":"john@example.com","phone":"555-0001","address":"1 Main St"}'

# List products
curl http://localhost:8080/api/v1/products

# Place an order (use IDs from above responses)
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"items":[{"productId":1,"quantity":2},{"productId":2,"quantity":1}]}'

# List customer orders
curl http://localhost:8080/api/v1/orders/customer/1

# Cancel an order
curl -X POST http://localhost:8080/api/v1/orders/1/cancel \
  -H "Content-Type: application/json" \
  -d '{"reason":"Changed my mind"}'
```
