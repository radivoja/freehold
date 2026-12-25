# Freehold

Landowner-to-customer goods marketplace built with microservices architecture, running locally with Docker Compose and MiniStack (AWS emulation).

## Architecture

```
                         Browser ------------- Cognito (login)
                            |
                  nginx + web app (React)
                            |  /api
             API Gateway + Lambda Authorizer
                 (role check via DynamoDB)
                            |
          +-----------------+-----------------+
          |                 |                 |
     Marketplace          Goods <--- REST --- Order
       (Java)             (Java)            (Kotlin)
          |                 |                 |
          +--------+--------+                 |
                   |                          |
            freehold_goods              freehold_order
             (PostgreSQL)                (PostgreSQL)

                   Order ----> SQS ----> Goods
                             (buy events)
                                          |
                                     DynamoDB
                                    (buy-events)
```

- **nginx** serves the web app and passes `/api` calls on to API Gateway, which sends them to the right service.
- **Order** calls Goods directly to get the current price and seller, and to reserve or return stock. After a successful order, it publishes buy events to SQS.
- **Goods** consumes buy events from SQS and stores them in DynamoDB for the Sales page and admin overview.
- **Marketplace** reads the same database as Goods and shows only what is up for sale. Seller names come from DynamoDB.

## Services

| Service | Language | Port | Description |
|---------|----------|------|-------------|
| Goods | Java / Spring Boot | 8090 | Landowners manage their goods, put them on sale, stock is reserved here |
| Marketplace | Java / Spring Boot | 8091 | Public list of goods for sale, with search and sorting |
| Order | Kotlin / Spring Boot | 8093 | Cart, orders, cancelling, user list for the admin |
| SPA | React / Vite | 3000 | Web app with different views per role |

## Tech Stack

**Backend:** Java 21, Kotlin 2.4.21, Spring Boot 4.2.1

**Frontend:** React 18, Vite 5, React Router 6

**Database:** PostgreSQL 16 (ddl-auto=update)

**AWS (emulated via MiniStack 1.6.3):**
- Cognito (users, one group per role)
- API Gateway v2 (routing to the services)
- Lambda, Python 3.11 (authorizer, role assignment after sign-up)
- SQS (`order-events` queue for buy events)
- DynamoDB (`rbac-permissions` for roles, `freehold-users` for user data, `buy-events` for purchase history)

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
| http://localhost:3000 | Web app |
| http://localhost:8090/goods | Goods API |
| http://localhost:8091/marketplace/market | Marketplace API |
| http://localhost:8093/order/orders | Order API |
| http://localhost:4566 | MiniStack (AWS emulator) |
| http://localhost:5050 | pgAdmin |

The first start creates the test users and 100 random goods. The market is empty until a landowner puts something on sale.

After changing one service, rebuild only that one:

```bash
docker compose up -d --build --no-deps goods
```

## Stopping

| Command | What happens to the data |
|---------|--------------------------|
| `docker compose stop` | Everything is kept |
| `docker compose down` | Users are kept, goods and orders start over |
| `docker compose down -v` | Everything starts over |

## Authentication

Every user has one role, stored as a Cognito group: LANDOWNER, CUSTOMER or ADMIN. The web app sends the login token with every API call, and it is checked twice:

1. **Lambda Authorizer** reads the role from the token and looks up in DynamoDB which routes that role may call. It does not verify the token's signature.
2. **Spring Security** in each service verifies the token's signature, checks the role again, and makes sure users only reach their own goods, orders and cart.

Reserving and returning stock is only open to the order service, which sends a shared secret (`GOODS_SERVICE_SECRET`).

The permissions per role are in `ministack/01-init-aws.sh` and are loaded on every start.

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

## How It Works

### Putting goods on sale

A landowner calls `PUT /goods/{id}/sell/{amount}`. Goods checks the owner and the stock, then moves that amount from storage to the market. Marketplace shows it right away.

### Placing an order

1. Order gets the name, price and seller of each item from Goods. If the price has changed since it was put in the cart, the order is refused.
2. The order is saved as PENDING and the stock is reserved, for all items or none.
3. The order becomes PLACED, or FAILED if the stock could not be reserved.

### Order status

```
PENDING -> PLACED -> CONFIRMED -> SHIPPED -> DELIVERED
   |          |
   |          +-> CANCELLING -> CANCELLED  (stock is returned)
   |
   +-> FAILED  (stock could not be reserved)
```

Only PLACED orders can be cancelled. CONFIRMED, SHIPPED and DELIVERED can only be set by an admin through the API.

## API Endpoints

Paths are the same through the gateway (`http://localhost:3000/api/...`) and directly on the service port. An admin can use all of them except reserve and restore.

### Goods (:8090)

| Method | Endpoint | Who | Description |
|--------|----------|-----|-------------|
| GET | /goods | LANDOWNER | List own goods (admin sees all) |
| GET | /goods/{id} | Logged in | Get goods by ID |
| POST | /goods | LANDOWNER | Create goods |
| PUT | /goods/{id} | Owner | Update goods |
| DELETE | /goods/{id} | Owner | Delete goods |
| PUT | /goods/{id}/sell/{amount} | Owner | Put on sale |
| PUT | /goods/{id}/produce/{amount} | Owner | Add to storage |
| PUT | /goods/{id}/supply/{amount} | Owner | Take from storage |
| GET | /goods/events/{landownerId} | LANDOWNER | List buy events for a landowner |
| GET | /goods/events?date=YYYY-MM-DD | ADMIN | List all buy events for a date |
| POST | /goods/reserve | Order service | Reserve stock for an order |
| POST | /goods/restore | Order service | Return stock of a cancelled order |

### Marketplace (:8091)

| Method | Endpoint | Who | Description |
|--------|----------|-----|-------------|
| GET | /marketplace/market | Everyone | List goods for sale |

### Order (:8093)

| Method | Endpoint | Who | Description |
|--------|----------|-----|-------------|
| GET | /order/cart/{customerId} | CUSTOMER | Get own cart |
| POST | /order/cart | CUSTOMER | Add to cart |
| PATCH | /order/cart/{id}?quantity=X | CUSTOMER | Change quantity |
| DELETE | /order/cart/{id} | CUSTOMER | Remove from cart |
| DELETE | /order/cart/clear/{customerId} | CUSTOMER | Empty the cart |
| POST | /order/orders | CUSTOMER | Place an order |
| GET | /order/orders | CUSTOMER | List own orders (admin sees all) |
| GET | /order/orders/{id} | CUSTOMER | Get own order |
| GET | /order/orders/customer/{customerId} | CUSTOMER | List own orders, without pages |
| GET | /order/orders/seller/{sellerId} | LANDOWNER | List orders with own goods |
| PATCH | /order/orders/{id}/cancel | CUSTOMER | Cancel own order |
| PATCH | /order/orders/{id}/status?status=X | ADMIN | Set the status |
| GET | /order/admin/users | ADMIN | List all users |

`GET /goods`, `/marketplace/market`, `/order/orders` and `/order/orders/seller/{sellerId}` return pages and accept `page`, `size`, `sort` and `direction`. Goods and marketplace also accept `search`.

## Role-Based Views

**LANDOWNER** — Own goods (create, delete, put on sale), marketplace, incoming orders with their goods, sales page (purchase events)

**CUSTOMER** — Marketplace, cart, own orders (place and cancel)

**ADMIN** — All goods and orders, marketplace, admin panel (orders, goods, users, purchases by date)

## Not Built Yet

- Landowners confirming and shipping their orders
- Editing goods in the web app (the API can do it)
- Saving newly registered users in `freehold-users`, so they are missing from the admin's user list
- Hot reload with `npm run dev`. It fails for now: Vite needs a setting for the login library, and the login settings (`config.json`) only exist in the container
- Hosting the web app on S3 and CloudFront. The init script already creates both, along with an invoice bucket and an `audit-log` table, but nothing uses them

## Project Structure

```
freehold/
├── goods/               Java/Maven - Goods service
├── marketplace/         Java/Maven - Marketplace service
├── order/               Kotlin/Maven - Order service (own Dockerfile)
├── spa/                 React/Vite - Web app
├── lambda/              Python - Authorizer and role assignment after sign-up
├── ministack/           AWS init script (Cognito, Lambda, API Gateway, DynamoDB, S3)
├── postgres/            Creates the two databases
├── pgadmin/             pgAdmin connection settings
├── Dockerfile           Builds goods and marketplace
└── docker-compose.yml   Starts everything
```
