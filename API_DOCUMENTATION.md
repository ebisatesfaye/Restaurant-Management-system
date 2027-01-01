# REST API Documentation — Restaurant Management System

**Base URL:** `http://localhost:8080`  
**Swagger UI:** `http://localhost:8080/swagger` (alias `/docs`)  
**OpenAPI 3.0 Spec:** `http://localhost:8080/api/openapi.json`  
**Content-Type:** `application/json; charset=UTF-8`  
**CORS:** Enabled (`Access-Control-Allow-Origin: *`) so external student groups and the frontend can consume every service independently.

---

## Authentication & Authorization

Protected endpoints require an HTTP `Authorization` header using a Bearer token obtained from `POST /api/auth/login` or `POST /api/auth/register`:

```http
Authorization: Bearer <token>
```

### Standard Error Response Format

```json
{
  "status": 400,
  "error": "Descriptive validation or authorization error message"
}
```

### HTTP Status Codes Used
- `200 OK` — Successful read, update, login, logout, or delete
- `201 Created` — Successful resource creation or user registration
- `204 No Content` — CORS `OPTIONS` preflight response
- `400 Bad Request` — Missing/invalid input, duplicate email/category, invalid date or guest count
- `401 Unauthorized` — Missing, invalid, or expired Bearer token, or wrong login credentials
- `403 Forbidden` — Authenticated user lacks required role or attempted to modify another customer's reservation
- `404 Not Found` — Resource or route does not exist
- `405 Method Not Allowed` — Unsupported HTTP method for an existing endpoint
- `409 Conflict` — Duplicate active reservation or duplicate review by the same user for the same restaurant
- `429 Too Many Requests` — Rate limit exceeded on login or registration
- `500 Internal Server Error` — Unexpected server or database error (never exposes credentials or stack traces)

### Optional Pagination
List endpoints (`GET /api/users`, `GET /api/restaurants`, `GET /api/reservations`, `GET /api/reviews`) accept optional `?page=1&limit=20` query parameters.

---

## 1. Service Health & Discovery

### `GET /api/health` (also `GET /` and `GET /api`)
- **Auth:** Public
- **Response (`200 OK`):**
```json
{
  "service": "Restaurant Management System REST API",
  "status": "UP",
  "databaseConnected": true,
  "endpoints": [
    "/api/auth/register",
    "/api/auth/login",
    "/api/auth/logout",
    "/api/auth/me",
    "/api/users",
    "/api/restaurants",
    "/api/restaurants/{id}/categories",
    "/api/categories",
    "/api/categories/{id}/items",
    "/api/menu-items",
    "/api/reservations",
    "/api/reviews",
    "/api/restaurants/{id}/reviews",
    "/api/statistics"
  ]
}
```

---

## 2. Authentication Endpoints

### `POST /api/auth/register`
Registers a new `CUSTOMER` account and returns a session token.

- **Auth:** Public
- **Request Body:**
```json
{
  "fullName": "Hana Tadesse",
  "email": "hana@example.com",
  "password": "Password123"
}
```
- **Response (`201 Created`):**
```json
{
  "message": "Registration successful",
  "token": "x7Kp...base64url...",
  "user": {
    "id": 5,
    "fullName": "Hana Tadesse",
    "email": "hana@example.com",
    "role": "CUSTOMER",
    "createdAt": "2026-12-29T10:00:00Z"
  }
}
```

### `POST /api/auth/login`
Authenticates an existing user and issues a Bearer token.

- **Auth:** Public
- **Request Body:**
```json
{
  "email": "abebe@customer.com",
  "password": "Customer@123"
}
```
- **Response (`200 OK`):**
```json
{
  "message": "Login successful",
  "token": "9LmQ...base64url...",
  "user": {
    "id": 3,
    "fullName": "Abebe Bikila",
    "email": "abebe@customer.com",
    "role": "CUSTOMER",
    "createdAt": "2026-12-29T09:30:00Z"
  }
}
```

### `POST /api/auth/logout`
Invalidates the active Bearer token.

- **Auth:** Any authenticated user
- **Response (`200 OK`):**
```json
{
  "status": 200,
  "message": "Logged out successfully"
}
```

### `GET /api/auth/me`
Returns the profile of the currently authenticated user.

- **Auth:** Any authenticated user
- **Response (`200 OK`):**
```json
{
  "id": 3,
  "fullName": "Abebe Bikila",
  "email": "abebe@customer.com",
  "role": "CUSTOMER",
  "createdAt": "2026-12-29T09:30:00Z"
}
```

### `PUT /api/auth/me`
Updates the authenticated user's own profile (`fullName`, optional `phone`, `address`, and `bio`). Active session metadata is refreshed immediately.

- **Auth:** Any authenticated user
- **Request Body:**
```json
{
  "fullName": "Abebe B.",
  "phone": "+251-91-123-4567",
  "address": "Bole, Addis Ababa",
  "bio": "Prefer vegetarian platters and Ethiopian coffee."
}
```
- **Response (`200 OK`):** Updated `User` object without password.

### `GET /api/auth/me/summary`
Returns the authenticated user's account metadata and activity counts (`totalReservations`, `pendingReservations`, `confirmedReservations`, `cancelledReservations`, `totalReviews`).

- **Auth:** Any authenticated user
- **Response (`200 OK`):**
```json
{
  "totalReservations": 3,
  "pendingReservations": 1,
  "confirmedReservations": 2,
  "cancelledReservations": 0,
  "totalReviews": 2,
  "userId": 3,
  "role": "CUSTOMER",
  "createdAt": "2026-12-29T09:30:00Z"
}
```

### `POST /api/auth/change-email`
Updates the authenticated user's email address after verifying `currentPassword`. Returns `409 Conflict` if the email is already in use.

- **Auth:** Any authenticated user
- **Request Body:**
```json
{
  "newEmail": "abebe.new@example.com",
  "currentPassword": "Customer@123"
}
```
- **Response (`200 OK`):** Updated `User` object without password.

### `POST /api/auth/change-password`
Changes the authenticated user's password after verifying `currentPassword`. Revokes other active sessions for the user while keeping the current token valid.

- **Auth:** Any authenticated user
- **Request Body:**
```json
{
  "currentPassword": "Customer@123",
  "newPassword": "NewPassword@123"
}
```
- **Response (`200 OK`):** `{ "status": 200, "message": "Password updated successfully" }`

### `DELETE /api/auth/me`
Permanently deletes the authenticated user's account (and cascading reservations/reviews) after verifying `currentPassword`. Prevents deleting the last remaining `ADMIN`.

- **Auth:** Any authenticated user
- **Request Body:**
```json
{
  "currentPassword": "Customer@123"
}
```
- **Response (`200 OK`):** `{ "status": 200, "message": "Account deleted successfully" }`

---

## 3. User Management Endpoints (Admin Only)

### `GET /api/users`
Lists all registered users (passwords omitted).
- **Auth:** `ADMIN`
- **Response (`200 OK`):** JSON array of `User` objects.

### `POST /api/users`
Creates a user with a specified role (`ADMIN`, `MANAGER`, or `CUSTOMER`).
- **Auth:** `ADMIN`
- **Request Body:**
```json
{
  "fullName": "Selam Tesfaye",
  "email": "selam.manager@restaurant.com",
  "password": "Manager@123",
  "role": "MANAGER"
}
```
- **Response (`201 Created`):** Created `User` object without password.

### `PUT /api/users/{id}`
Updates a user's full name and role.
- **Auth:** `ADMIN`
- **Path Parameter:** `id` (integer user ID)
- **Request Body:**
```json
{
  "fullName": "Selam Tesfaye",
  "role": "MANAGER"
}
```
- **Response (`200 OK`):** Updated `User` object.

### `DELETE /api/users/{id}`
Deletes a user account (prevents deleting yourself or the last remaining `ADMIN`).
- **Auth:** `ADMIN`
- **Response (`200 OK`):**
```json
{
  "status": 200,
  "message": "User deleted successfully"
}
```

---

## 4. Restaurant Management Endpoints

### `GET /api/restaurants`
Lists all restaurants with their average rating and review count.
- **Auth:** Public
- **Query Parameter (optional):** `?search=abyssinia`
- **Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "name": "Abyssinia Heritage Kitchen",
    "description": "Authentic Ethiopian platters, freshly roasted coffee ceremonies, and warm evening hospitality.",
    "address": "Bole Medhanialem Road 42, Addis Ababa",
    "phone": "+251-11-662-4100",
    "openingTime": "08:00",
    "closingTime": "22:30",
    "createdAt": "2026-12-29T09:30:00Z",
    "averageRating": 4.5,
    "reviewCount": 2
  }
]
```

### `GET /api/restaurants/{id}`
Retrieves details for a single restaurant.
- **Auth:** Public
- **Path Parameter:** `id` (restaurant ID)
- **Response (`200 OK`):** Single `Restaurant` object (or `404 Not Found`).

### `POST /api/restaurants`
Creates a new restaurant.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:**
```json
{
  "name": "Lake Tana Bistro",
  "description": "Fresh grilled fish and lakeside dining.",
  "address": "Bahir Dar Waterfront 10",
  "phone": "+251-58-220-1122",
  "openingTime": "09:00",
  "closingTime": "22:00"
}
```
- **Response (`201 Created`):** Created `Restaurant` object.

### `PUT /api/restaurants/{id}`
Updates an existing restaurant.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:** Same fields as `POST /api/restaurants`.
- **Response (`200 OK`):** Updated `Restaurant` object.

### `DELETE /api/restaurants/{id}`
Deletes a restaurant and its cascading categories, items, reservations, and reviews.
- **Auth:** `ADMIN`, `MANAGER`
- **Response (`200 OK`):**
```json
{
  "status": 200,
  "message": "Restaurant deleted successfully"
}
```

---

## 5. Menu Management Endpoints

### `GET /api/restaurants/{id}/menu`
Returns the restaurant's complete menu (categories with nested `items` plus a flat `items` list) in a single call.
- **Auth:** Public
- **Path Parameter:** `id` (restaurant ID)
- **Response (`200 OK`):** `{ "restaurantId": 1, "restaurantName": "...", "categories": [...], "items": [...] }`

### `GET /api/restaurants/{id}/categories`
Lists all menu categories belonging to a restaurant.
- **Auth:** Public
- **Path Parameter:** `id` (restaurant ID)
- **Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "restaurantId": 1,
    "name": "Traditional Platters",
    "description": "Signature communal injera platters prepared daily",
    "restaurantName": "Abyssinia Heritage Kitchen"
  }
]
```

### `GET /api/categories/{id}`
Retrieves a single menu category.
- **Auth:** Public
- **Response (`200 OK`):** Single `MenuCategory` object.

### `POST /api/categories`
Creates a new menu category.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:**
```json
{
  "restaurantId": 1,
  "name": "Appetizers",
  "description": "Light starters and soups"
}
```
- **Response (`201 Created`):** Created `MenuCategory` object.

### `PUT /api/categories/{id}`
Updates a menu category.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:**
```json
{
  "restaurantId": 1,
  "name": "Starters & Salads",
  "description": "Fresh starters and seasonal salads"
}
```
- **Response (`200 OK`):** Updated `MenuCategory` object.

### `DELETE /api/categories/{id}`
Deletes a menu category and its menu items.
- **Auth:** `ADMIN`, `MANAGER`
- **Response (`200 OK`):** `{ "status": 200, "message": "Menu category deleted successfully" }`

### `GET /api/categories/{id}/items`
Lists all menu items in a category.
- **Auth:** Public
- **Path Parameter:** `id` (category ID)
- **Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "categoryId": 1,
    "name": "Beyaynetu Special",
    "description": "Colorful vegan platter with lentils, split peas, collard greens, and beets on teff injera.",
    "price": 14.50,
    "availability": true,
    "categoryName": "Traditional Platters",
    "restaurantId": 1
  }
]
```

### `GET /api/menu-items/{id}`
Retrieves a single menu item.
- **Auth:** Public
- **Response (`200 OK`):** Single `MenuItem` object.

### `POST /api/menu-items`
Creates a menu item under a category.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:**
```json
{
  "categoryId": 1,
  "name": "Kitfo Platter",
  "description": "Seasoned minced beef with ayib cheese and kocho.",
  "price": 19.50,
  "availability": true
}
```
- **Response (`201 Created`):** Created `MenuItem` object.

### `PUT /api/menu-items/{id}`
Updates a menu item's fields and availability.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:** Same fields as `POST /api/menu-items`.
- **Response (`200 OK`):** Updated `MenuItem` object.

### `PATCH /api/menu-items/{id}/availability` (also supports `PUT`)
Toggles or sets item availability without resending all fields.
- **Auth:** `ADMIN`, `MANAGER`
- **Request Body:**
```json
{
  "availability": false
}
```
- **Response (`200 OK`):** Updated `MenuItem` object.

### `DELETE /api/menu-items/{id}`
Deletes a menu item.
- **Auth:** `ADMIN`, `MANAGER`
- **Response (`200 OK`):** `{ "status": 200, "message": "Menu item deleted successfully" }`

---

## 6. Reservation & Booking History Endpoints

### `POST /api/reservations`
Creates a new table reservation (status starts as `PENDING`). Validates date is not in the past, time is within restaurant opening/closing hours, and `numberOfGuests` is between `1` and `50`.
- **Auth:** Any authenticated user (`CUSTOMER`, `MANAGER`, `ADMIN`)
- **Request Body:**
```json
{
  "restaurantId": 1,
  "reservationDate": "2027-02-14",
  "reservationTime": "19:30",
  "numberOfGuests": 4
}
```
- **Response (`201 Created`):**
```json
{
  "id": 6,
  "userId": 3,
  "restaurantId": 1,
  "reservationDate": "2027-02-14",
  "reservationTime": "19:30",
  "numberOfGuests": 4,
  "status": "PENDING",
  "createdAt": "2026-12-29T10:15:00Z",
  "customerName": "Abebe Bikila",
  "customerEmail": "abebe@customer.com",
  "restaurantName": "Abyssinia Heritage Kitchen"
}
```

### `GET /api/reservations`
Retrieves reservation history.
- `CUSTOMER`: returns **only** their own reservations.
- `ADMIN` / `MANAGER`: returns **all** reservations.
- **Auth:** Any authenticated user
- **Query Parameters (optional):** `?status=PENDING|CONFIRMED|CANCELLED` and `?restaurantId=1`
- **Response (`200 OK`):** JSON array of `Reservation` objects.

### `GET /api/reservations/{id}`
Retrieves a single reservation (`403 Forbidden` if a `CUSTOMER` requests another customer's reservation).
- **Auth:** Owner or `ADMIN` / `MANAGER`
- **Response (`200 OK`):** Single `Reservation` object.

### `PUT /api/reservations/{id}/status` (also supports `PATCH`)
Updates reservation status.
- `ADMIN` / `MANAGER`: may set `CONFIRMED`, `CANCELLED`, or `PENDING`.
- `CUSTOMER`: may **only** set `CANCELLED` on their own reservation (`403 Forbidden` otherwise).
- **Auth:** Owner or `ADMIN` / `MANAGER`
- **Request Body:**
```json
{
  "status": "CONFIRMED"
}
```
- **Response (`200 OK`):** Updated `Reservation` object.

### `DELETE /api/reservations/{id}`
Deletes a reservation record (`CUSTOMER` can only delete their own; `ADMIN`/`MANAGER` can delete any).
- **Auth:** Owner or `ADMIN` / `MANAGER`
- **Response (`200 OK`):** `{ "status": 200, "message": "Reservation deleted successfully" }`

---

## 7. Ratings & Reviews Endpoints

### `POST /api/reviews`
Submits a rating (1–5) and written comment for a restaurant. Returns `409 Conflict` if the user has already reviewed this restaurant.
- **Auth:** Any authenticated user
- **Request Body:**
```json
{
  "restaurantId": 1,
  "rating": 5,
  "comment": "Fantastic service and authentic Ethiopian dishes!"
}
```
- **Response (`201 Created`):**
```json
{
  "id": 6,
  "userId": 3,
  "restaurantId": 1,
  "rating": 5,
  "comment": "Fantastic service and authentic Ethiopian dishes!",
  "createdAt": "2026-12-29T10:20:00Z",
  "userName": "Abebe Bikila",
  "restaurantName": "Abyssinia Heritage Kitchen"
}
```

### `PUT /api/reviews/{id}`
Updates an existing review (only the review's author may edit it).
- **Auth:** Review author
- **Request Body:** `{ "rating": 4, "comment": "Updated comment" }`
- **Response (`200 OK`):** Updated `Review` object.

### `DELETE /api/reviews/{id}`
Deletes a review (review author, `ADMIN`, or `MANAGER`).
- **Auth:** Review author or `ADMIN` / `MANAGER`
- **Response (`200 OK`):** `{ "status": 200, "message": "Review deleted successfully" }`

### `GET /api/restaurants/{id}/reviews`
Returns all reviews for a restaurant along with its calculated `averageRating` and `reviewCount`.
- **Auth:** Public
- **Path Parameter:** `id` (restaurant ID)
- **Response (`200 OK`):**
```json
{
  "restaurantId": 1,
  "restaurantName": "Abyssinia Heritage Kitchen",
  "averageRating": 4.5,
  "reviewCount": 2,
  "reviews": [
    {
      "id": 1,
      "userId": 3,
      "restaurantId": 1,
      "rating": 5,
      "comment": "Wonderful Doro Wat and authentic coffee ceremony. Warm service for our tour group!",
      "createdAt": "2026-12-29T09:30:00Z",
      "userName": "Abebe Bikila",
      "restaurantName": "Abyssinia Heritage Kitchen"
    }
  ]
}
```

### `GET /api/reviews`
Returns up to 50 most recent reviews across all restaurants.
- **Auth:** Public
- **Response (`200 OK`):** JSON array of `Review` objects.

---

## 8. Visitor & Reservation Statistics Endpoint

### `GET /api/statistics`
Returns system-wide user, restaurant, reservation, and review metrics.
- **Auth:** `ADMIN`, `MANAGER` (`CUSTOMER` receives `403 Forbidden`)
- **Response (`200 OK`):**
```json
{
  "totalUsers": 4,
  "totalRestaurants": 3,
  "totalReservations": 5,
  "pendingReservations": 2,
  "confirmedReservations": 2,
  "cancelledReservations": 1,
  "totalReviews": 5
}
```
