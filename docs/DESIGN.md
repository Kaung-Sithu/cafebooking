# Design and implementation decisions

This document explains **why** the application is built the way it is.
Use it to prepare for the demo and questions.

---

## 1. Requirement checklist

| CA requirement | Where it is in the code |
|---|---|
| Java Spring Boot backend | `pom.xml`, `CafebookingApplication` |
| Clear structure / architectural principles | Package-by-feature; Controller → Service → Repository layers; DTOs separate from entities (§2) |
| Relational database | PostgreSQL via Spring Data JPA / Hibernate (`application.properties`) |
| Multiple related entities | `Customer`, `CafeTable`, `Booking`, `AppUser`; `Booking` is many-to-one to both `Customer` and `CafeTable` (§3) |
| CRUD | Customers, tables, bookings (+ create/toggle/delete for users) |
| Input validation | Jakarta Validation on `*Form` DTOs + business rules in services (§4) |
| Suitable user interface | Thymeleaf templates, shared layout fragment, `style.css` |
| State management | Login session, session-remembered booking-sheet date, flash messages, booking status lifecycle (§5) |
| Authentication & authorisation | Spring Security form login, BCrypt, STAFF/ADMIN roles, URL rules + `@PreAuthorize` (§6) |
| Web security controls | CSRF, CSP and other headers, session fixation protection, secure cookies, no stack traces, output escaping (§6) |
| Error handling & logging | `GlobalExceptionHandler`, custom error pages, SLF4J logging, login event logging (§7) |
| Debugging & testing | JUnit 5 + Mockito unit tests, MockMvc integration tests, `docs/TESTING.md` (§8) |
| Git | `.gitignore`, README §6, commit history |
| Deployment configuration | Profiles, environment variables, Dockerfile, docker-compose (README §5) |

---

## 2. Architecture

```
Browser ──HTTP──► Controller ──► Service ──► Repository ──► PostgreSQL
   ▲               (web)         (rules)     (Spring Data)
   └── HTML ◄── Thymeleaf template ◄── Model
```

* **Controller** – handles HTTP only: reads the request, calls the service, chooses
  the view or redirect. No business rules.
* **Service** – business rules and transactions (`@Transactional`). This is the only
  place that decides whether a booking is allowed.
* **Repository** – `JpaRepository` interfaces; Spring Data generates the SQL from
  method names (e.g. `findByCafeTableIdAndBookingDateAndStatusIn`).
* **Entity** – maps to a table. **DTO / Form** – the data a form submits.

**Package-by-feature** (`booking/`, `customer/` …) instead of package-by-layer
(`controllers/`, `services/` …): everything for one feature is together, as in the
module's `course/` and `trainer/` packages.

**Why separate Form DTOs from entities?**
1. The form sends `customerId`/`tableId`, while the entity holds `Customer`/`CafeTable` objects.
2. Users cannot set fields they should not control (id, status, createdBy, createdAt) –
   this prevents *mass assignment*.
3. Validation messages belong to the form, not to the database model.

**Constructor injection** is used everywhere (no `@Autowired` fields), so dependencies
are explicit and classes are easy to unit test with mocks.

---

## 3. Data model

```mermaid
erDiagram
    CUSTOMER ||--o{ BOOKING : makes
    CAFE_TABLE ||--o{ BOOKING : "is reserved by"
    CUSTOMER {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar phone
    }
    CAFE_TABLE {
        bigint id PK
        int table_number UK
        int seats
        varchar area
        boolean active
    }
    BOOKING {
        bigint id PK
        bigint customer_id FK
        bigint table_id FK
        date booking_date
        time start_time
        int party_size
        varchar status
        varchar notes
        varchar created_by
        timestamp created_at
    }
    APP_USER {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar role
        boolean enabled
    }
```

* `Booking` → `Customer` and `Booking` → `CafeTable` are `@ManyToOne(optional = false)`,
  giving NOT NULL foreign keys `customer_id` and `table_id`.
* The relationship is mapped on the "many" side only. A customer's history is loaded with
  a repository query (`findByCustomerIdOrderBy…`) instead of a lazy `@OneToMany`
  collection, which avoids lazy-loading errors because `spring.jpa.open-in-view=false`.
* Enums are stored with `EnumType.STRING` ("CONFIRMED"), not ordinal numbers, so adding
  a new value later cannot corrupt existing rows.
* `cafe_table` – "table" is an SQL reserved word.
* `created_by` is stored as the username text rather than a foreign key to `app_user`,
  so deleting a staff account does not delete or break the history of their bookings.
* **Deleting** a customer or table that has bookings is refused by the service (it would
  break a foreign key and lose history). Tables can be marked *inactive* instead.

---

## 4. Validation – two levels

| Level | Where | Examples |
|---|---|---|
| Format | Annotations on DTOs, triggered by `@Valid` | `@NotBlank`, `@Size`, `@Email`, `@Pattern` (phone), `@Min/@Max` (party size), `@FutureOrPresent` (date) |
| Business rules | Service throws `BusinessRuleException` | table already booked for an overlapping time; party bigger than table; table inactive; start time outside opening hours or already passed; duplicate email / table number / username; illegal status change |

The controller turns a `BusinessRuleException` into a form error on the right field
(`FormErrors.apply`) so the user sees it next to the input, exactly like an annotation error.

HTML attributes such as `min`, `max`, `maxlength` help the user, but the forms use
`novalidate` and **all checks are repeated on the server**, because browser checks can be
bypassed with a tool like Postman.

**Double-booking check** (`BookingService.checkTableIsFree`): load the table's CONFIRMED
and SEATED bookings for that date, and reject if any overlaps. Two 90-minute bookings
overlap if each starts before the other ends (`BookingPolicy.overlaps`). On update the
booking's own id is skipped so it does not clash with itself.

---

## 5. State management

| State | Where it is kept | Why |
|---|---|---|
| Who is logged in | Server-side `HttpSession` (Spring Security), identified by the `JSESSIONID` cookie | HTTP is stateless; the session links requests to a user |
| Selected day on the booking sheet | `HttpSession` attribute `bookings.selectedDate` | Staff go to edit a booking and come back to the same day |
| Success/error messages after a redirect | Flash attributes (`RedirectAttributes`) | Survive exactly one redirect, then disappear |
| Form input after a validation error | The form DTO in the `Model` | The form is redisplayed with the user's values and errors |
| Booking lifecycle | `status` column + `BookingStatus.getNextStatuses()` | Only allowed transitions (e.g. cannot complete a booking that was never seated) |
| Permanent data | PostgreSQL | Survives restarts |

**Post/Redirect/Get**: every successful POST redirects to a GET page, so refreshing the
browser does not submit the form twice.

Session settings: 30-minute timeout, `HttpOnly` and `SameSite=Lax` cookie, `Secure` in prod,
cookie-only tracking (no `;jsessionid=` in URLs).

---

## 6. Security

**Authentication**
* Form login at `/login`; users are loaded from `app_user` by `AppUserDetailsService`.
* Passwords stored as **BCrypt** hashes (salted, deliberately slow). Plain passwords are
  never stored or logged.
* Password rule for new accounts: 8–72 characters with a letter and a number.
* Disabled accounts cannot log in. Logout is a POST (CSRF-protected) and destroys the session.

**Authorisation** – two layers (defence in depth):
1. URL rules in `SecurityConfig` (`/users/**` and table changes need ADMIN; everything
   except `/login` and static files needs login).
2. `@PreAuthorize("hasRole('ADMIN')")` on sensitive controller methods (deleting bookings,
   customers, tables).

Hiding admin buttons in the templates is only for usability – the server checks every request.

**Other controls**

| Threat | Control |
|---|---|
| Cross-Site Request Forgery | Spring Security CSRF tokens; Thymeleaf adds the hidden token to every `th:action` form |
| Cross-Site Scripting | `th:text` escapes output; Content-Security-Policy allows scripts/styles only from the app itself (no inline JS – confirmation dialogs are in `app.js`) |
| SQL injection | Spring Data JPA uses parameterised queries; no SQL strings are built from input |
| Clickjacking | `X-Frame-Options: DENY`, CSP `frame-ancestors 'none'` |
| Session fixation | New session id after login (`migrateSession`) |
| Session hijacking | `HttpOnly`, `SameSite=Lax`, `Secure` (prod) cookie; session timeout |
| Information leakage | No stack traces/exception messages in error pages; generic login error message (does not reveal whether the username exists) |
| Secrets in source code | DB and admin passwords come from environment variables; `.env` is git-ignored |
| Brute force (detection) | Every failed login is logged with the username (`AuthenticationEventLogger`) |

---

## 7. Error handling and logging

* `GlobalExceptionHandler` (`@ControllerAdvice`) catches exceptions from all controllers:
  * `ResourceNotFoundException` / unknown URL → **404** page
  * bad parameter (e.g. `/bookings/abc/edit`) → **400** page
  * `AccessDeniedException` → **403** page
  * anything else → **500** page with a short **reference code**; the full stack trace is
    logged with the same code, so a user can report "ref 3f9a2c1b" and the developer can find it.
* Errors outside controllers (e.g. Spring Security's 403) use the same templates through
  Spring Boot's error page support (`templates/error/403.html`, etc.).
* The JSON API has its own handlers that return `{"error": "..."}` instead of HTML.
* **Logging** with SLF4J (Logback):
  * INFO – created/updated/deleted records, status changes, logins
  * WARN – failed logins, access denied, rejected status changes, permanent deletes
  * DEBUG – booking clash details (dev profile only)
  * ERROR – unexpected exceptions with stack trace
* Dev logs to the console at DEBUG; prod logs at INFO to console and a rolling file
  (`logs/cafebooking.log`, 10 MB × 14 files).

---

## 8. Testing approach

* **Unit tests** (`BookingServiceTest`, `BookingPolicyAndStatusTest`) – the booking rules,
  with repositories mocked by Mockito and a fixed `Clock`, so tests do not depend on the
  real date or a database.
* **Integration tests** (`SecurityIntegrationTest`, `CustomerCrudIntegrationTest`) – start
  the whole application with an H2 database and send requests through MockMvc, including
  the Spring Security filter chain.
* **Manual tests** – `docs/TESTING.md` lists browser and Postman tests and has a debugging log.

Injecting `java.time.Clock` instead of calling `LocalDate.now()` directly is what makes the
"time has already passed" rule testable.

---

## 9. Known limitations / possible improvements

* `ddl-auto=update` creates the schema automatically; a real production system would use
  versioned migrations (Flyway or Liquibase).
* No customer self-service booking page yet – the JSON availability API is the starting point for one.
* No account lockout after repeated failed logins (failures are logged only).
* Pagination would be needed for very large customer lists.
