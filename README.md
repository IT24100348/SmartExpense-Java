# SmartExpense — Java edition
A local personal finance portfolio application. Java 21, Spring Boot 3.5, Spring Data JPA, H2, Spring Security (BCrypt and CSRF), vanilla HTML/CSS/JS. Authentication uses server sessions and controller-level ownership checks.

## Run on Windows
Install JDK 21 and Apache Maven 3.9+, then open this folder in VS Code. Run `java -version`, `mvn -version`, then `mvn spring-boot:run`. Open http://localhost:8080. Register and use Load sample data. H2 creates a local database in data/ automatically. No npm or Python required.

## Features
Registration, login/logout, monthly dashboard, transaction CRUD, category spending chart, budget tracking, search, sample transactions and CSV export. Amounts are stored as integer cents in LKR.

## Tests
Run `mvn test`. GitHub Actions runs `mvn verify`. Maven and dependency downloads were unavailable in the generation environment; build, tests and browser behavior must be verified locally before publishing. This is an AI-assisted learning project, not production-ready. No deployment, rate limiting, password recovery or HTTPS configuration is included.

## API
GET /api/csrf obtains a CSRF token for POST requests (X-XSRF-TOKEN). POST /api/register, /api/login, /api/logout, /api/transaction, /api/delete, /api/budget, /api/sample. GET /api/me, /api/dashboard?month=2026-12, /api/export?month=2026-12. Private endpoints require the session cookie.

## Manual verification
Register two accounts; add/edit/delete a transaction, set a budget, export CSV, restart and verify persistence. Verify that one account cannot read or change another account's entries. Check that POST without CSRF is rejected.
