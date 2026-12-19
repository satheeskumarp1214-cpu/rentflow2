# RentFlow backend (Spring Boot 3, Java 17, MySQL)

## Run
1. Install Java 17+, Maven, MySQL 8. Start MySQL (the `rentflow` database is created automatically).
2. `export DB_USER=root DB_PASSWORD=yourpassword` (or edit `application.properties`).
3. `mvn spring-boot:run` — API on http://localhost:8080. Tables are created automatically.

Demo users (password `Rentflow@123`): admin, manager, finance (invoices/payments/deposits), staff (maintenance only).

## Try it
```
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"manager","password":"Rentflow@123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
H="Authorization: Bearer $TOKEN"; J='Content-Type: application/json'
curl -X POST localhost:8080/api/owners -H "$H" -H "$J" -d '{"name":"Rajesh Kumar","phone":"9841022110"}'
curl -X POST localhost:8080/api/properties -H "$H" -H "$J" -d '{"name":"Marina Heights","ownerId":1,"category":"RESIDENTIAL","address":"Adyar, Chennai"}'
curl -X POST localhost:8080/api/units -H "$H" -H "$J" -d '{"propertyId":1,"unitNo":"A-101","floor":1,"areaSqFt":950,"monthlyRent":28000}'
curl -X POST localhost:8080/api/tenants -H "$H" -H "$J" -d '{"name":"Anita Sharma","phone":"9884011223"}'
curl -X POST localhost:8080/api/leases -H "$H" -H "$J" -d '{"tenantId":1,"unitId":1,"startDate":"2026-12-01","endDate":"2027-11-30","monthlyRent":28000,"deposit":84000,"dueDay":5}'
curl -X POST "localhost:8080/api/invoices/generate?month=2026-12" -H "$H"
curl -X POST localhost:8080/api/invoices/1/payments -H "$H" -H "$J" -d '{"amount":10000,"mode":"UPI","reference":"UPI123"}'
curl localhost:8080/api/dashboard -H "$H"
```

## Endpoints
- `POST /api/auth/login`
- `/api/owners`, `/api/properties`, `/api/units`, `/api/tenants` — paginated list, get, create, update (`?page=0&size=20`)
- `/api/leases` — create, `/{id}/renew`, `/{id}/terminate`, `/expiring`, `/{id}/deposit`, `/{id}/deposit/deductions`
- `/api/invoices` — `/generate?month=YYYY-MM`, `/{id}/payments`, `/lease/{id}`, `/outstanding-by-tenant`
- `/api/maintenance` — CRUD plus `PATCH /{id}` for status, assignment, resolution
- `/api/dashboard`, `/api/audit` (admin only)

## Business rules implemented
No overlapping leases; only vacant units leasable; invoice payments cannot exceed balance (partials allowed); terminating a lease cancels future unpaid invoices and frees the unit; deposit deductions capped at refundable balance; role-based access; every key action written to the audit log.

## Not yet done
Multi-organisation data isolation, document upload, notifications, automated tests, React frontend.
