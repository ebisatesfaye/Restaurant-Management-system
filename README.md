# Restaurant Management System

A complete, layered Web Services application for managing restaurants, menus, table reservations, ratings/reviews, and visitor statistics. Built with **plain Java** (`com.sun.net.httpserver.HttpServer`), **JDBC + MySQL**, **Gson**, and **plain HTML/CSS/Vanilla JavaScript** with zero backend or frontend frameworks.

---

## Technology Stack

- **Backend:** Plain Java (Java 17+) using `com.sun.net.httpserver.HttpServer`
- **Database:** MySQL 8.x connected via JDBC (`mysql-connector-j`) with `PreparedStatement`
- **JSON Processing:** Gson (`com.google.code.gson:gson`)
- **Security:** PBKDF2WithHmacSHA256 password hashing (65,536 iterations + random salt), Bearer token sessions, role-based access control (`ADMIN`, `MANAGER`, `CUSTOMER`)
- **Frontend:** Plain HTML5, CSS3, and Vanilla JavaScript (`fetch()`)
- **Build / Dependencies:** Maven (`backend/pom.xml`)

---

## Project Structure

```text
Restaurant-Management-system/
├── backend/
│   ├── .env.example
│   ├── .env               (gitignored local runtime config)
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/restaurant/
│       │   │   ├── Main.java
│       │   │   ├── config/
│       │   │   │   ├── DatabaseConfig.java
│       │   │   │   ├── EnvConfig.java
│       │   │   │   └── SchemaMigrator.java
│       │   │   ├── model/
│       │   │   ├── dao/
│       │   │   ├── service/
│       │   │   ├── controller/
│       │   │   └── util/
│       │   └── resources/
│       │       └── database.sql
│       └── test/java/com/restaurant/
├── frontend/
│   ├── index.html
│   ├── login.html
│   ├── register.html
│   ├── dashboard.html
│   ├── restaurants.html
│   ├── menu.html
│   ├── reservations.html
│   ├── reviews.html
│   ├── css/style.css
│   └── js/
│       ├── api.js
│       └── app.js
├── document/
├── API_DOCUMENTATION.md
└── README.md
```

---

## Implemented Functionalities

1. **Authentication & Authorization**
   - Customer registration (`POST /api/auth/register`)
   - Login / Logout with PBKDF2 password verification, rate limiting, and Bearer token sessions
   - Dedicated user profile page (`frontend/profile.html`): update name, phone, address, and bio (`PUT /api/auth/me`), change email (`POST /api/auth/change-email`), change password with other-session revocation (`POST /api/auth/change-password`), view activity summary (`GET /api/auth/me/summary`), and delete own account (`DELETE /api/auth/me`)
   - Role-based access control for `ADMIN`, `MANAGER`, and `CUSTOMER`
   - Admin user management (`GET/POST/PUT/DELETE /api/users`)
2. **Restaurant Management**
   - Create, search/list, view details, update, and delete restaurants
3. **Menu Management**
   - Full CRUD for menu categories per restaurant
   - Full CRUD for menu items per category + quick availability toggling
4. **Table Reservations & Booking History**
   - Validated booking (rejects past date/time, outside opening hours, invalid guest counts)
   - Customers view and cancel only their own reservations
   - Managers and Admins view all reservations, filter by status/restaurant, confirm, reject/cancel, or delete
5. **Ratings & Reviews**
   - Authenticated users submit ratings (1–5) and written comments
   - Server calculates and returns average rating and review count per restaurant
6. **Visitor Statistics Dashboard**
   - Displays total users, total restaurants, total reservations, pending, confirmed, and cancelled counts

---

## Prerequisites

- Java Development Kit (JDK 17 or 21)
- Apache Maven 3.8+
- MySQL Server 8.x
- Python 3 (or any static HTTP server) for serving `frontend/`

---

## 1. Database Setup

1. Load the schema and sample data into MySQL (existing databases automatically receive optional `users.phone`, `users.address`, and `users.bio` columns on server startup, or run `backend/src/main/resources/migrations/001_user_profile_fields.sql`):

```bash
sudo mysql < backend/src/main/resources/database.sql
```

2. Configure all backend environment variables in **one file**: `backend/.env` (copy from `backend/.env.example`):

```bash
cp backend/.env.example backend/.env
```

All backend settings are loaded and monitored from `backend/.env`:
- `DB_URL` (or `DATABASE_URL`) — JDBC MySQL/TiDB URL
- `DB_USER` / `DB_PASSWORD` — Database credentials
- `SERVER_PORT` / `SERVER_THREADS` — HTTP port (`8080`) and worker thread pool (`16`)
- `APP_TIMEZONE` — IANA timezone for date/time checks (e.g., `UTC` or `Africa/Addis_Ababa`)
- `CORS_ALLOWED_ORIGIN` — Allowed CORS origin (`*` by default)
- `TOKEN_TTL_HOURS`, `LOGIN_RATE_LIMIT_PER_MIN`, `REGISTER_RATE_LIMIT_PER_MIN`, `MAX_REQUEST_BODY_BYTES`

If using local MySQL, create the dedicated user matching your `backend/.env` credentials:

```bash
sudo mysql -e "CREATE USER IF NOT EXISTS 'restaurant_user'@'localhost' IDENTIFIED BY 'change_me'; GRANT ALL PRIVILEGES ON restaurant_management.* TO 'restaurant_user'@'localhost'; FLUSH PRIVILEGES;"
```

> **Environment Precedence:** OS environment variables override `backend/.env` (useful for cloud deployments). Dynamic settings such as `DB_URL`, `DB_USER`, `DB_PASSWORD`, `APP_TIMEZONE`, `CORS_ALLOWED_ORIGIN`, and `TOKEN_TTL_HOURS` are automatically picked up when `backend/.env` is updated.

---

## 2. Running the Backend REST API

From the repository root:

```bash
cd backend
mvn compile exec:java
```

The REST API starts on `http://localhost:8080`. Verify health:

```bash
curl http://localhost:8080/api/health
```

Browse interactive API docs with **Swagger UI** (also accessible at `/docs`) or import the **OpenAPI 3.0** specification into Postman/Insomnia:

- Swagger UI: `http://localhost:8080/swagger`
- OpenAPI Spec: `http://localhost:8080/api/openapi.json`

Run unit tests:

```bash
cd backend
mvn test
```

---

## 3. Running the Frontend

In a separate terminal, serve the `frontend/` directory over HTTP (using Python's built-in static server):

```bash
cd frontend
python3 -m http.server 5500
```

Open `http://localhost:5500/index.html` in your browser.

---

## Default Sample Accounts (Local Development Only)

> Remove or disable the quick-fill demo buttons in `frontend/login.html` and rotate default passwords before exposing the app publicly.

| Role | Email | Password |
| :--- | :--- | :--- |
| **ADMIN** | `admin@restaurant.com` | `Admin@123` |
| **MANAGER** | `manager@restaurant.com` | `Manager@123` |
| **CUSTOMER** | `abebe@customer.com` | `Customer@123` |
| **CUSTOMER** | `sara@customer.com` | `Customer@123` |

---

## REST API Summary

See [API_DOCUMENTATION.md](API_DOCUMENTATION.md) for complete parameters, HTTP status codes, and JSON examples.

| Group | Method & Path | Access |
| :--- | :--- | :--- |
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET/PUT/DELETE /api/auth/me`, `GET /api/auth/me/summary`, `POST /api/auth/change-email`, `POST /api/auth/change-password` | Public / Auth |
| Users | `GET /api/users`, `POST /api/users`, `PUT /api/users/{id}`, `DELETE /api/users/{id}` | `ADMIN` |
| Restaurants | `GET /api/restaurants`, `GET /api/restaurants/{id}`, `GET /api/restaurants/{id}/menu`, `POST /api/restaurants`, `PUT /api/restaurants/{id}`, `DELETE /api/restaurants/{id}` | Public (GET) / `ADMIN`, `MANAGER` |
| Categories | `GET /api/restaurants/{id}/categories`, `GET /api/categories/{id}`, `POST /api/categories`, `PUT /api/categories/{id}`, `DELETE /api/categories/{id}` | Public (GET) / `ADMIN`, `MANAGER` |
| Menu Items | `GET /api/categories/{id}/items`, `GET /api/menu-items/{id}`, `POST /api/menu-items`, `PUT /api/menu-items/{id}`, `PATCH /api/menu-items/{id}/availability`, `DELETE /api/menu-items/{id}` | Public (GET) / `ADMIN`, `MANAGER` |
| Reservations | `POST /api/reservations`, `GET /api/reservations`, `GET /api/reservations/{id}`, `PUT /api/reservations/{id}/status`, `DELETE /api/reservations/{id}` | Authenticated (`CUSTOMER` own only / `ADMIN`, `MANAGER` all) |
| Reviews | `POST /api/reviews`, `PUT /api/reviews/{id}`, `DELETE /api/reviews/{id}`, `GET /api/restaurants/{id}/reviews`, `GET /api/reviews` | Authenticated (write; author/staff delete) / Public (GET) |
| Statistics | `GET /api/statistics` | `ADMIN`, `MANAGER` |
