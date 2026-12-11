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
Right-click `src/test/java` → **Run 'All Tests'**, or `./mvnw test`.
Tests use an in-memory H2 database, so PostgreSQL does not need to be running.

### Trying "forgot password" locally
There is no mail server in development, so the reset email is **printed in the IntelliJ
Run console** instead of being sent. Log out → *Forgot your password?* → enter `staff` →
copy the link from the `DEV EMAIL` block in the console into the browser.
(In production the same email is really sent, see §5.)

### Testing the REST API
Open `http/booking-api.http` and click **Run All Requests in File** while the app is running.

---

## 3. Features and who can use them

| Feature | STAFF | ADMIN |
|---|:-:|:-:|
| Log in / log out | ✔ | ✔ |
| Forgot password (email reset link) – no login needed | ✔ | ✔ |
| My account: change own password and email | ✔ | ✔ |
| Dashboard (today's bookings, guests, next bookings) | ✔ | ✔ |
| Customers: list, search, view history, add, edit | ✔ | ✔ |
| Customers: delete (only if no bookings) | | ✔ |
| Bookings: daily sheet, create, edit, seat / complete / cancel / no-show | ✔ | ✔ |
| Bookings: permanently delete | | ✔ |
| Tables: view | ✔ | ✔ |
| Tables: add, edit, deactivate, delete | | ✔ |
| Staff accounts: add, enable/disable, delete | | ✔ |
| JSON API: read bookings `GET /api/bookings`, free tables `GET /api/availability` | ✔ | ✔ |
| JSON API: create / update / delete bookings (`POST/PUT/DELETE /api/bookings`) | | ✔ |

---

## 4. Project structure

```
src/main/java/ie/dbs/cafebooking
├── CafebookingApplication.java
├── booking/      Booking entity, BookingStatus, BookingPolicy, form DTO, repository, service, controller
├── customer/     Customer entity, form DTO, repository, service, controller
├── table/        CafeTable entity, TableArea, form DTO, repository, service, controller
├── user/         AppUser entity, Role, PasswordPolicy, form DTO, repository, service, controller
├── account/      Forgot/reset password (PasswordResetToken, service, notifiers), My account page
├── security/     SecurityConfig, AppUserDetailsService, AuthenticationEventLogger
├── api/          BookingApiController, AvailabilityApiController, ApiExceptionHandler (JSON)
├── home/         Dashboard + login page
├── common/       Exceptions, GlobalExceptionHandler, GlobalModelAttributes, FormErrors
└── config/       AppConfig (Clock), DataSeeder

src/main/resources
├── application.properties         shared settings (values from environment variables)
├── application-dev.properties     local development
├── application-prod.properties    deployment
├── templates/   fragments/layout.html, account/, booking/, customer/, table/, user/, error/, home, login
└── static/      css/style.css, js/app.js

http/booking-api.http                IntelliJ HTTP Client tests for the REST API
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
| `APP_BASE_URL` | public address used in reset-password links, e.g. `https://cafe.example.com` | ✔ |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | SMTP server for reset emails | ✔ (to send emails) |
| `APP_MAIL_ENABLED` | `false` prints reset emails to the log instead (local testing only) | |
| `PORT` | HTTP port (default 8080) | |
| `DDL_AUTO` | Hibernate schema mode (prod default `validate`; use `update` once on an empty database) | |

| Setting | dev | prod |
|---|---|---|
| Database credentials | local defaults or environment variables | environment variables only |
| `ddl-auto` | `update` (changes the schema) | `validate` (only checks it) |
| `show-sql` | `true` | `false` |
| Logging (our package) | DEBUG, console | INFO, console + `logs/cafebooking.log` |
| Demo data / dev accounts | yes | no |
| Session cookie | normal | `Secure` (HTTPS only) |
| Reset emails | printed in the console | sent by SMTP |

The prod profile **refuses to start** if the database, admin password or base URL
variables are missing. `GET /actuator/health` (public) returns `{"status":"UP"}` when the
app and its database are working. Deployment platforms use it as a health check.

**Option A – build a JAR with the Maven Wrapper and run it outside IntelliJ**
```bash
# 1. Build (runs the tests; wait for BUILD SUCCESS)
./mvnw clean package          # Windows: .\mvnw.cmd clean package

# 2. Run the JAR (PostgreSQL runs separately - it is not inside the JAR)
java -jar target/cafebooking-1.0.0.jar                    # dev profile, local database

# prod profile: set the variables first (they apply to this terminal only)
export SPRING_PROFILES_ACTIVE=prod DB_URL=jdbc:postgresql://localhost:5432/cafe_booking_prod \
       DB_USERNAME=... DB_PASSWORD=... ADMIN_PASSWORD=... APP_BASE_URL=http://localhost:8080 \
       APP_MAIL_ENABLED=false DDL_AUTO=update   # update only for the first run on an empty DB
java -jar target/cafebooking-1.0.0.jar
```
Port 8080 busy? Add `--server.port=9090`.

**Option B – Docker (app + PostgreSQL)**
```bash
cp .env.example .env      # then edit the passwords
docker compose up --build
```

---

## 6. Git workflow

The project is on GitHub. After each piece of work:
```bash
git status                      # check only the intended files changed - no passwords!
git add .
git commit -m "Add REST API for booking domain"
git push
```
Work on a feature branch per piece of work (`git checkout -b feature/booking-status`),
commit small, meaningful changes, and merge to `main` when the feature works.
`.gitignore` keeps `target/`, IDE files, logs and `.env` (secrets) out of the repository.
