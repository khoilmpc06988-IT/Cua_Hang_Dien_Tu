# Store API

Spring Boot 4.2 / Java 26 backend for the SQL Server database `CuaHangDienTu2`.
The API uses the database's Vietnamese table and column names internally and
returns JSON DTOs with English field names. It does not create or migrate the
database automatically.

## Database setup

Run these scripts in SQL Server, in order:

1. `CuaHangDienTu2.sql`
2. `Index_CuaHangDienTu.sql`
3. `View_CuaHangDienTu.sql`
4. `Function_CuaHangDienTu.sql`
5. `Procedure_CuaHangDienTu.sql`
6. `Trigger_CuaHangDienTu.sql`
7. `Data_CuaHangDienTu.sql` (optional sample data)

The consolidated `CuaHangDienTu_Database_HoanChinh.sql` targets a database named
`CuaHangDienTu`; use `CuaHangDienTu2.sql` instead when running the companion
procedure, view, function and data scripts, which target `CuaHangDienTu2`.

## Run

Set `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` in the environment. The
database URL defaults to local SQL Server database `CuaHangDienTu2`; override
it with `DB_URL` when needed. `JWT_SECRET` must contain at least 32 UTF-8 bytes.

```powershell
$env:DB_USERNAME = "your-sql-login"
$env:DB_PASSWORD = "your-sql-password"
$env:JWT_SECRET = "replace-with-a-random-secret-of-at-least-32-bytes"
.\mvnw.cmd spring-boot:run
```

The API listens on port `8080` by default (`PORT` can override it). When the
application starts successfully, it opens the Swagger UI in the default browser.
Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`.
Use `.\mvnw.cmd test` to run the automated tests.

## API v1

Public endpoints:

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/auth/register` | Register a customer and return a JWT |
| POST | `/api/v1/auth/login` | Login using username or email |
| GET | `/api/v1/categories` | List visible categories |
| GET | `/api/v1/brands` | List visible brands |
| GET | `/api/v1/products` | Search/filter products; supports `page`, `size`, `q`, `categoryId`, `brandId`, `minPrice`, `maxPrice`, `sort` |
| GET | `/api/v1/products/{productId}` | Product detail, active variants and images |

Authenticated endpoints require `Authorization: Bearer <accessToken>`:

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/admin/products` | List all products, including hidden, inactive and soft-deleted products (ADMIN only) |
| GET | `/api/v1/admin/orders` | List orders for all customers; supports `page`, `size`, and `status` (ADMIN only) |
| GET | `/api/v1/admin/orders/{orderId}` | Get any non-deleted order and its line items (ADMIN only) |
| GET | `/api/v1/cart` | Get current user's active cart |
| POST | `/api/v1/cart/items` | Add `{ "variantId": 1, "quantity": 1 }` |
| PUT | `/api/v1/cart/items/{variantId}` | Set `{ "quantity": 2 }` |
| DELETE | `/api/v1/cart/items/{variantId}` | Remove an item |
| GET | `/api/v1/orders` | List only the current user's orders; optional `status` |
| GET | `/api/v1/orders/{orderId}` | Get an owned order and its line items |
| POST | `/api/v1/orders/{orderId}/cancel` | Cancel an owned order with `{ "reason": "..." }` |

## Create an administrator

The first admin can be created once through the bootstrap endpoint. Set a
private bootstrap token in the server environment before starting the API:

```powershell
$env:ADMIN_BOOTSTRAP_TOKEN = "use-a-long-random-one-time-secret"
```

Send `POST /api/v1/admin/bootstrap` with header
`X-Admin-Bootstrap-Token: <ADMIN_BOOTSTRAP_TOKEN>` and JSON:

```json
{
  "username": "admin01",
  "email": "admin01@example.com",
  "password": "choose-a-unique-password"
}
```

The password must contain at least 12 characters. The API hashes it using
BCrypt, grants only the `ADMIN` role, and returns a JWT so the new admin can
sign in immediately. Bootstrap is refused once an active admin exists. Keep
the bootstrap token private and remove `ADMIN_BOOTSTRAP_TOKEN` from the server
environment after creating the first admin.

An existing admin can create additional admin accounts using
`POST /api/v1/admin/users` with the same JSON body and
`Authorization: Bearer <admin-accessToken>`. This route is restricted to users
with the `ADMIN` role.

Cart updates and order cancellation call the corresponding stored procedures
already defined by the database scripts. Registration requires the `KHACH_HANG`
role, so run the sample-data script or seed that role before registering users.
The sample users contain placeholder password hashes and cannot be used to log
in; create a new account through the API.

If a login identifier is both an active account's email and another active
account's username, the email takes precedence. The other account can sign in
using its own email address.

## Current scope

This initial backend implements customer authentication, one-time admin
provisioning, product discovery, cart management, and order lookup/cancellation.
Checkout/order creation, payment-provider callbacks, general administration,
inventory management, promotions, and reviews are not exposed yet. In
particular, checkout is not implemented because the database scripts do not
provide a single checkout procedure to atomically validate stock, create the
order snapshot, and reserve inventory.
