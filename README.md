# RentFlow – full stack (React + Spring Boot + MySQL)

1. Backend: open a terminal in `rentflow-backend`, then:
   `$env:DB_PASSWORD="your_mysql_password"` then `mvn spring-boot:run` (port 8080). Sample data loads on first start.
2. Frontend: open a second terminal in `rentflow-frontend`, then:
   `npm.cmd install` then `npm.cmd run dev` (port 5173).
3. Open http://localhost:5173 and sign in as manager / Rentflow@123 (also admin, finance, staff).

If you ran an older version, first run: mysql -u root -p -e "DROP DATABASE rentflow;"
