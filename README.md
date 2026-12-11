# Café Booking System

A web application for a small café to manage **table reservations**. Front-of-house
staff record customers, take bookings, and work the daily booking sheet (seat →
complete, cancel, no-show). Managers also manage the tables and staff accounts.

Built for **B7IS134 Advanced Web Development** (Dublin Business School).

| | |
|---|---|
| Backend | Java 21, Spring Boot 4.1.1 (Spring MVC, Spring Data JPA, Spring Security, Validation) |
| Database | PostgreSQL (H2 in-memory for automated tests only) |
| UI | Thymeleaf server-side templates + one shared CSS file |
| Build | Maven |

---

## 1. The business case

A busy café in Dublin takes table bookings by phone and walk-in. Paper booking
books cause double-bookings, lost customer details, and no record of no-shows.
This system gives the café:

* one place for customer contact details and their booking history;
* bookings that **cannot double-book a table** or seat more people than a table holds;
* a daily booking sheet with the status of every table;
* separate permissions for staff and the manager.

**Booking rules** (see `BookingPolicy`): the café opens 08:00–21:00, bookings start
every 30 minutes from 08:00 to 19:30, each booking holds a table for 90 minutes.

---

## 2. Running it locally (IntelliJ)

**You need:** JDK 21, IntelliJ IDEA, PostgreSQL + pgAdmin (as in the module setup guides).

1. In pgAdmin create a database called `cafe_booking`
   (Query Tool on the `postgres` database: `CREATE DATABASE cafe_booking;`).
2. Open the project folder in IntelliJ (File → Open → select the folder with `pom.xml`)
   and wait for Maven to finish downloading.
3. If your PostgreSQL username/password is not `postgres` / `postgres`, set them in
   **Run → Edit Configurations → Environment variables**:
   `DB_USERNAME=postgres;DB_PASSWORD=yourpassword`
4. Run `CafebookingApplication`. Hibernate creates the tables and demo data is added on first start.
5. Open <http://localhost:8080> and log in:

| Username | Password | Role |
|---|---|---|
| `admin` | `Admin12345` | ADMIN (manager) |
| `staff` | `Staff12345` | STAFF |

These accounts exist **only in the dev profile**. In production the admin password
must be provided with the `ADMIN_PASSWORD` environment variable.

If Maven reports that it cannot find Spring Boot `4.1.1`, change the `<version>` inside
`<parent>` in `pom.xml` to the 4.x version your IntelliJ project wizard offers, then reload Maven.

### Running the tests
Right-click `src/test/java` → **Run 'All Tests'**, or `mvn test`.
Tests use an in-memory H2 database, so PostgreSQL does not need to be running.

---

## 3. Features and who can use them

| Feature | STAFF | ADMIN |
|---|:-:|:-:|
| Log in / log out | ✔ | ✔ |
| Dashboard (today's bookings, guests, next bookings) | ✔ | ✔ |
| Customers: list, search, view history, add, edit | ✔ | ✔ |
| Customers: delete (only if no bookings) | | ✔ |
| Bookings: daily sheet, create, edit, seat / complete / cancel / no-show | ✔ | ✔ |
| Bookings: permanently delete | | ✔ |
| Tables: view | ✔ | ✔ |
| Tables: add, edit, deactivate, delete | | ✔ |
| Staff accounts: add, enable/disable, delete | | ✔ |
| JSON API `GET /api/availability` | ✔ | ✔ |

---

## 4. Project structure

```
src/main/java/ie/dbs/cafebooking
├── CafebookingApplication.java
├── booking/      Booking entity, BookingStatus, BookingPolicy, form DTO, repository, service, controller
├── customer/     Customer entity, form DTO, repository, service, controller
├── table/        CafeTable entity, TableArea, form DTO, repository, service, controller
├── user/         AppUser entity, Role, form DTO, repository, service, controller
├── security/     SecurityConfig, AppUserDetailsService, AuthenticationEventLogger
├── api/          AvailabilityApiController (JSON)
├── home/         Dashboard + login page
├── common/       Exceptions, GlobalExceptionHandler, GlobalModelAttributes, FormErrors
└── config/       AppConfig (Clock), DataSeeder

src/main/resources
├── application.properties         shared settings (values from environment variables)
├── application-dev.properties     local development
├── application-prod.properties    deployment
├── templates/   fragments/layout.html, booking/, customer/, table/, user/, error/, home, login
└── static/      css/style.css, js/app.js
```

Each feature package follows **Controller → Service → Repository → Entity**, the
same layering used in the module practicals. See `docs/DESIGN.md` for the reasoning.

---

## 5. Deployment (outside the development environment)

All environment-specific values are read from **environment variables**, so the same
jar runs anywhere:

| Variable | Purpose | Required in prod |
|---|---|:-:|
| `SPRING_PROFILES_ACTIVE` | `prod` | ✔ |
| `DB_URL` | e.g. `jdbc:postgresql://host:5432/cafe_booking` | ✔ |
| `DB_USERNAME`, `DB_PASSWORD` | database login | ✔ |
| `ADMIN_PASSWORD` | password for the first admin account | ✔ |
| `PORT` | HTTP port (default 8080) | |
| `DDL_AUTO` | Hibernate schema mode (default `update`) | |

The prod profile turns on template caching, secure (HTTPS-only) session cookies,
file logging to `logs/cafebooking.log`, and turns off demo data.
It **refuses to start** if the database or admin password variables are missing.

**Option A – plain jar**
```bash
mvn clean package
SPRING_PROFILES_ACTIVE=prod DB_URL=... DB_USERNAME=... DB_PASSWORD=... ADMIN_PASSWORD=... \
  java -jar target/cafebooking-1.0.0.jar
```

**Option B – Docker (app + PostgreSQL)**
```bash
cp .env.example .env      # then edit the passwords
docker compose up --build
```

---

## 6. Git workflow

```bash
git init
git add .
git commit -m "Initial commit: café booking system"
git branch -M main
git remote add origin https://github.com/<your-username>/cafebooking.git
git push -u origin main
```
Work on a feature branch per piece of work (`git checkout -b feature/booking-status`),
commit small, meaningful changes, and merge to `main` when the feature works.
`.gitignore` keeps `target/`, IDE files, logs and `.env` (secrets) out of the repository.
