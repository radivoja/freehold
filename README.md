# Freehold

Serbian artisan food & spirits marketplace built with microservices architecture, running locally with Docker Compose and MiniStack (AWS emulation).

## Architecture

```
                           Browser
                              |
                       Cognito (login)
                              |
                         SPA (React)
                              |
                 API Gateway + Lambda Authorizer
                    (JWT + RBAC via DynamoDB)
                              |
          +------------+------+------+-------------+
          |            |             |              |
     Production   Marketplace     Order       Notification
      (Java)       (Java)       (Kotlin)     (Python/FastAPI)
          |            |             |
          |    SQS     |             |
          +---(goods-listings)-->+   |
          |                         |
          +------------+------+------+
                              |
                         PostgreSQL
```

In production the SPA is a static bundle on S3 served by CloudFront. API Gateway validates JWT tokens at the edge and routes requests to the backend services. Locally, nginx proxies API calls from the SPA to backend containers.

The Lambda Authorizer validates JWT signatures, reads `cognito:groups` from the token, and checks route permissions against a DynamoDB table. Each Spring Boot service enforces the same roles as defense in depth.

## Services

| Service | Language | Port | Description |
|---------|----------|------|-------------|
| Goods | Java / Spring Boot | 8090 | Goods CRUD, owner isolation, "Put on Sale", stock reservation, Datafaker seeder |
| Marketplace | Java / Spring Boot | 8091 | Marketplace listings, reads from goods DB |
| Order | Kotlin / Spring Boot | 8093 | Order lifecycle, cart, cancel with stock restore, admin user listing via Cognito |
| Notification | Python / FastAPI | 8092 | Event-driven alerts via SQS consumer |
| SPA | React / Vite | 3000 | Frontend — login, marketplace, orders, admin panel, role-aware UI |

## Tech Stack

**Backend:** Spring Boot 3.2.3, Kotlin 1.9.22, Python 3.11, FastAPI

**Frontend:** React 18, Vite 5, React Router 6

**Database:** PostgreSQL 16 (ddl-auto=update)

**AWS (emulated via MiniStack):**
- Cognito (user pools, groups for RBAC, post-confirmation Lambda trigger)
- API Gateway v2 (HTTP proxy routing, Lambda authorizer)
- Lambda (JWT + RBAC authorizer, post-confirmation group assignment)
- SQS (goods-listings, production-orders, production-results queues)
- SNS (notification topics)
- S3 + CloudFront (SPA static hosting)
- DynamoDB (RBAC permissions table, audit logging)
- CloudWatch (metrics)

**Infrastructure:** Docker Compose, nginx, Maven

## Prerequisites

- Docker runtime (Docker Desktop, Rancher Desktop, etc.)

No local Java, Kotlin, Maven, Node.js or AWS CLI needed. Everything builds and runs inside containers.

## Running

```bash
docker compose up --build
```

| URL | What |
|-----|------|
| http://localhost:3000 | SPA |
| http://localhost:8090 | Goods API |
| http://localhost:8091 | Marketplace API |
| http://localhost:8093 | Order API |
| http://localhost:4566 | MiniStack (AWS emulator) |
| http://localhost:5050 | pgAdmin (admin@freehold.com/admin) |

## SPA Development

For hot-reload frontend development without Docker:

```bash
cd spa
npm install
npm run dev
```

Vite proxies API calls to backend services on their local ports.

## Authentication

Three-layer authentication and authorization using AWS Cognito:

1. **Cognito Groups** — each user belongs to one group: LANDOWNER, CUSTOMER, or ADMIN. The group is embedded in the JWT as `cognito:groups`.
2. **Lambda Authorizer** — validates JWT signature (JWKS), reads `cognito:groups`, checks route permissions against a DynamoDB table, and returns Allow/Deny before the request reaches any service.
3. **Spring Boot Security** — defense in depth. Each backend validates the JWT again and enforces role-based access (`hasRole`) plus owner isolation (landlords can only manage their own goods).

**Test users** (all password `111111`):

| Email | Role |
|-------|------|
| landowner@freehold.com | LANDOWNER |
| landowner2@freehold.com | LANDOWNER |
| landowner3@freehold.com | LANDOWNER |
| customer@freehold.com | CUSTOMER |
| customer2@freehold.com | CUSTOMER |
| customer3@freehold.com | CUSTOMER |
| admin@freehold.com | ADMIN |

Login is required — unauthenticated users see only the login page. The SPA uses `amazon-cognito-identity-js` for authentication and attaches the JWT as a Bearer token on every API call.

| Route | Auth |
|-------|------|
| GET /goods/** | Public |
| POST/PUT/DELETE /goods/** | LANDOWNER or ADMIN |
| GET /market/** | Public |
| PUT /market/sell/** | LANDOWNER or ADMIN |
| POST /orders/** | CUSTOMER or ADMIN |
| GET /orders/** | Authenticated |
| GET /orders/seller/{id} | LANDOWNER, CUSTOMER or ADMIN |
| PATCH /orders/** | CUSTOMER or ADMIN |
| GET /admin/** | ADMIN |
| /notification/** | Public |

## Put on Sale Flow

```
Landlord calls PUT /goods/{id}/sell/{amount}
        |
  Production service
  (validates ownership, deducts stock, @Transactional)
        |
  Publishes GoodsListedEvent → SQS (goods-listings)
        |
  Marketplace listener
  (creates or updates per-good listing with seller ID)
```

If the SQS publish fails, the transaction rolls back and stock is unchanged (503 returned). Each production good gets its own marketplace listing keyed by `goodsId`, carrying the seller's identity and price.

## API Endpoints

### Goods (:8090)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | /goods | List own goods (admin sees all) |
| GET | /goods/{id} | Get goods by ID |
| POST | /goods | Create new goods |
| PUT | /goods/{id} | Update goods |
| DELETE | /goods/{id} | Delete goods |
| PUT | /goods/{id}/produce/{amount} | Increase quantity |
| PUT | /goods/{id}/sell/{amount} | Put on sale → SQS → marketplace |
| PUT | /goods/{id}/supply/{amount} | Legacy supply order |
| POST | /reserve | Reserve stock for order |
| POST | /restore | Restore stock on cancel |

### Marketplace (:8091)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | /market | List all listings |
| GET | /market/{type} | Filter by subcategory |
| PUT | /market/sell/{goodsId} | Sell one unit from a listing |
| PUT | /shipments/async/{type}/{amount} | Legacy async supply order via SQS |

### Order (:8093)

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | /orders | Place an order (reserves stock) |
| GET | /orders | List all orders |
| GET | /orders/{id} | Get order by ID |
| GET | /orders/customer/{customerId} | Get by customer |
| GET | /orders/seller/{sellerId} | Get orders containing seller's goods |
| PATCH | /orders/{id}/cancel | Cancel order (restores stock) |
| PATCH | /orders/{id}/status?status=X | Update status |
| GET | /admin/users | List all Cognito users with roles |

### Notification (:8092)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | /notifications | List all notifications |
| GET | /notifications/count | Get count |
| GET | /health | Health check |

## Order Lifecycle

```
PLACED -> CONFIRMED -> SHIPPED -> DELIVERED
   |                           -> CANCELLED
   +-> CANCELLED (customer cancel, restores stock)
   +-> FAILED (stock reservation failed)
```

## Role-Based Views

**LANDOWNER** — Goods management (CRUD, Put on Sale), Marketplace browsing, Incoming Orders (orders containing their goods)

**CUSTOMER** — Marketplace browsing, Cart, Order placement & cancellation

**ADMIN** — Read-only Admin Panel (all orders, all goods, all users), Marketplace & Orders browsing

## Project Structure

```
Freehold/
├── goods/               Java/Maven - Goods inventory service
├── marketplace/         Java/Maven - Marketplace service
├── order/               Kotlin/Maven - Order service
├── spa/                 React/Vite - Frontend
├── ministack/           AWS init scripts (Cognito, Lambda, API Gateway, DynamoDB, S3)
├── postgres/            Database init SQL
└── docker-compose.yml   Service orchestration
```

## Stopping

```bash
docker compose down
```
