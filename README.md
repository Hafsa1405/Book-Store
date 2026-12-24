# Online Bookstore

A RESTful Online Bookstore application built with Java and Spring Boot. It allows users to browse books, manage shopping carts, place orders, and manage their order history. Administrators can manage the book catalogue.

## Features

### Authentication and Authorization
- User registration and login.
- Password encryption using BCrypt.
- Role-based access control with `USER` and `ADMIN` roles.
- HTTP Basic authentication.
- Initial ADMIN account configured through `data.sql`.

### Book Management
- Create, retrieve, update, and delete books.
- Browse books with pagination and sorting.
- Filter books using supported search criteria.
- Validate book details and available stock.
- Restrict book management operations to administrators.

### Shopping Cart
- Retrieve the authenticated user's cart.
- Add books to the cart.
- Increase the quantity when an existing book is added again.
- Update and remove cart items.
- Validate requested quantities against available stock.
- Keep cart data isolated between users.

### Order Management
- Checkout using supported paymentStrategy methods.
- Generate orders from cart items.
- Track order status.
- View order history with pagination and sorting.
- Cancel eligible placed orders.
- Restore reserved book stock when an order is cancelled.
- Support idempotency keys to prevent duplicate checkout processing.

### Payment Processing
- Simulated payment processing through a dedicated paymentStrategy service.
- Handle successful and failed payment outcomes.
- Restore reserved inventory when payment fails.
- No external payment gateway integration.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Programming language |
| Spring Boot 4.1.3 | Application framework |
| Spring Web | REST APIs |
| Spring Data JPA | Database access |
| Spring Security | Authentication and authorization |
| Hibernate | ORM |
| H2 Database | In-memory database |
| Maven | Build and dependency management |
| JUnit 5 | Testing |
| Mockito | Mocking dependencies |
| MockMvc | API and integration testing |
| Lombok | Boilerplate reduction |
| MapStruct | Object mapping |

## Architecture

The application follows a layered architecture:

```text
Controller
    |
    v
Service Interface
    |
    v
Service Implementation
    |
    v
Repository
    |
    v
H2 Database
```

- **Controller layer:** Exposes REST endpoints and handles HTTP requests and responses.
- **Service layer:** Contains business logic and coordinates application operations.
- **Repository layer:** Handles database interactions using Spring Data JPA.
- **Entity layer:** Represents the application's persistent domain objects.
- **DTO layer:** Defines request and response objects.

## Getting Started

### Prerequisites

- Java 17 or later
- Maven
- IDE such as IntelliJ IDEA or Eclipse
- Postman (optional, for API testing)

### Clone the Repository

```bash
git clone https://github.com/Hafsa1405/Book-Store/tree/develop
```

### Build the Application

```bash
mvn clean install
```

### Run the Application

```bash
mvn spring-boot:run
```

The application runs at:

`http://localhost:8080`

### Development Profile

Development-specific settings are maintained in `application-dev.properties`.

To activate the development profile:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The H2 console and SQL logging are enabled only in the development profile.

## Database Configuration

The application uses an H2 in-memory database. It does not require an external database installation.

The database configuration is maintained in `application.properties`.

The initial ADMIN account is configured through `data.sql`, which is executed during application initialization according to the configured Spring SQL initialization settings.

When running with the development profile, the H2 console is available at:

`http://localhost:8080/h2-console`

Use the JDBC URL and credentials configured in the application properties.

## API Endpoints

All endpoints are prefixed with `/api`.

| Module | Method | Endpoint | Description |
|---|---|---|---|
| Authentication | POST | `/auth/register` | Register a user |
| Authentication | POST | `/auth/login` | Authenticate a user |
| Books | POST | `/books` | Create a book (ADMIN) |
| Books | GET | `/books` | Retrieve books |
| Books | GET | `/books/{bookId}` | Retrieve a book |
| Books | PUT | `/books/{bookId}` | Update a book (ADMIN) |
| Books | DELETE | `/books/{bookId}` | Delete a book (ADMIN) |
| Cart | GET | `/cart` | Retrieve the user's cart |
| Cart | POST | `/cart/items` | Add an item to the cart |
| Cart | PUT | `/cart/items/{bookId}` | Update item quantity |
| Cart | DELETE | `/cart/items/{bookId}` | Remove an item |
| Orders | POST | `/orders/checkout` | Place an order |
| Orders | GET | `/orders` | Retrieve order history |
| Orders | DELETE | `/orders/{orderId}` | Cancel an eligible order |

Authentication is required for protected endpoints. Book management operations require the ADMIN role.

## Checkout and Idempotency

Checkout uses an `Idempotency-Key` request header to identify a checkout operation.

Example:

```http
POST /api/orders/checkout
Idempotency-Key: checkout-001
Content-Type: application/json
```

Request body:

```json
{
  "paymentMethod": "CARD"
}
```

The checkout process reserves inventory, creates a pending order, processes payment, and updates the order based on the payment result.

A successful payment results in a `PLACED` order. A failed payment results in a `PAYMENT_FAILED` order and inventory compensation.

## Running Tests

Run all tests using:

```bash
mvn test
```

The test suite includes:
- Unit tests for application services.
- Controller tests using MockMvc.
- Repository integration tests.
- Authentication and authorization scenarios.
- Cart and order workflows.
- Inventory locking and idempotency-related tests.

## Known Limitations

- H2 is the only configured database. As an in-memory database, its data is not retained after the application stops.
- Payment processing is simulated; no external paymentStrategy gateway is integrated.
- Payment timeout recovery and reconciliation are not implemented.
- Refund processing is outside the current scope.
- Cancellation is supported for eligible placed orders; pending-payment cancellation is not implemented.

## Future Enhancements

- Integrate a real payment gateway.
- Introduce payment timeout handling and reconciliation.
- Implement refund processing.
- Add support for a production database such as PostgreSQL.
- Add more advanced search and filtering capabilities.
