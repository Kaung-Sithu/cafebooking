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
| Multiple related entities | `Customer`, `CafeTable`, `Booking`, `AppUser`, `PasswordResetToken`; `Booking` is many-to-one to both `Customer` and `CafeTable`; `PasswordResetToken` is many-to-one to `AppUser` (§3) |
| CRUD | Customers, tables, bookings (+ create/toggle/delete for users) – in the HTML pages and, for bookings, through the REST API |
| REST API & JSON (Week 7) | `/api/bookings` GET/GET-by-id/POST/PUT/DELETE with request/response DTOs and status codes (§10); `http/booking-api.http` |
| Input validation | Jakarta Validation on `*Form` DTOs + business rules in services (§4) |
| Suitable user interface | Thymeleaf templates, shared layout fragment, `style.css` |
| State management | Login session, session-remembered booking-sheet date, flash messages, booking status lifecycle (§5) |
| Authentication & authorisation | Spring Security form login, BCrypt, STAFF/ADMIN roles, URL rules + `@PreAuthorize`, forgot/reset password and change password (§6, §11) |
| Web security controls | CSRF, CSP and other headers, session fixation protection, secure cookies, no stack traces, output escaping (§6) |
| Error handling & logging | `GlobalExceptionHandler`, custom error pages, SLF4J logging, login event logging (§7) |
| Debugging & testing | JUnit + Mockito unit tests (Arrange–Act–Assert, normal/boundary/invalid cases), MockMvc integration tests, `.http` API tests, debugging log in `docs/TESTING.md` (§8) |
| Git | `.gitignore`, README §6, commit history |
| Deployment configuration | dev/prod profiles, environment variables, `ddl-auto=validate` in prod, `/actuator/health`, Maven Wrapper JAR build, Dockerfile, docker-compose (README §5) |

---

## 2. Architecture

```
Browser (staff)                         API client (IntelliJ HTTP Client / Postman)
   │  HTML forms, JSESSIONID cookie        │  JSON, same session cookie + CSRF header
   ▼                                       ▼
BookingController (@Controller)      BookingApiController (@RestController)
   │  returns Thymeleaf views              │  returns JSON DTOs (BookingApiResponse)
   └──────────────┬────────────────────────┘
                  ▼
            BookingService  ── the ONE place with the booking rules
                  ▼
   BookingRepository / CustomerRepository / CafeTableRepository (Spring Data JPA)
                  ▼
              PostgreSQL

Spring Security filter chain sits in front of both controllers.
HttpSession (server) holds the login and the selected booking-sheet date.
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
    APP_USER ||--o{ PASSWORD_RESET_TOKEN : "can request"
    APP_USER {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar email UK
        varchar role
        boolean enabled
    }
    PASSWORD_RESET_TOKEN {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamp expires_at
        timestamp used_at
        timestamp created_at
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

**State-management checkpoint (Part 5 lecture) for the selected booking-sheet day**

| Question | Answer |
|---|---|
| What must be remembered? | The day a staff member is looking at on the booking sheet |
| Why across requests? | They open a booking to edit or seat it, and must come back to the same day, not today |
| Whose is it? | One staff member's browser session only |
| Mechanism | `HttpSession`, because it is temporary and belongs to one user. It is not business data, so it is not stored in the database. A cookie would also work, but the session keeps the value on the server |
| Saved / read | Saved in `BookingController.listBookings` when `?date=` is given; read back there and in `showCreateForm` (pre-fills the booking date) |
| Lifetime | Until logout (session invalidated) or the 30-minute timeout |
| Isolation | Only the date is stored, under that user's `JSESSIONID`. A second browser or incognito window starts again at today |
| Security | Non-sensitive. The browser only holds the session ID; the value stays on the server. Dates arriving in `?date=` are type-checked (a bad value gives a 400 page). Permissions never come from session values, only from Spring Security |
| Inspect | DevTools → Network: `Set-Cookie: JSESSIONID=...` after login (a new ID because of session-fixation protection), then `Cookie: JSESSIONID=...` on every request |

Password reset tokens are **not** stored in the session: they must survive closing the
browser and be checked from a different device (the email link), so they are kept in
PostgreSQL with an expiry time.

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

## 10. REST API (Week 7)

The booking API is a second interface to the same business logic. It does not replace
the HTML pages.

| Operation | Endpoint | Success | Errors |
|---|---|---|---|
| List | `GET /api/bookings` (optional `?date=yyyy-MM-dd`) | 200 + JSON array | 400 bad date |
| Read one | `GET /api/bookings/{id}` | 200 | 404 |
| Create | `POST /api/bookings` | 201 + `Location` header | 400 validation / business rule / unknown customer or table |
| Update | `PUT /api/bookings/{id}` | 200 | 400, 404 |
| Delete | `DELETE /api/bookings/{id}` | 204 | 404 |
| Free tables | `GET /api/availability?date=&time=&partySize=` | 200 | 400 |

* **Request DTO** `BookingApiRequest`: customerId, tableId, bookingDate, startTime,
  partySize, notes. No id, status or createdBy, because the server sets those.
* **Response DTO** `BookingApiResponse`: ids plus display values (customer name, table
  number, end time). The JPA entity is never serialised directly.
* `BookingApiRequest.toBookingForm()` lets the API reuse `BookingService.createBooking` /
  `updateBooking`, so double-booking, capacity, opening-hours and related-ID checks are
  identical for both interfaces. Checking that `customerId` exists is the service's job;
  `@NotNull` only proves a value was sent.
* `ApiExceptionHandler` (`@RestControllerAdvice` for the `api` package, highest priority)
  returns JSON errors: `{"status":400,"error":"...","fieldErrors":{...}}`.
* **Security** (final-lecture policy): any logged-in user may `GET`; `POST/PUT/PATCH/DELETE`
  need ADMIN; CSRF stays on. A client sends the session cookie and an `X-CSRF-TOKEN`
  header. `http/booking-api.http` shows the whole sequence. A logged-out client gets 401,
  and a STAFF user who tries to change data gets 403.

---

## 11. Password hashing, forgot password and change password

**Hashing.** Passwords are stored only as BCrypt hashes (`passwordEncoder.encode`).
Logins and "current password" checks use `passwordEncoder.matches(raw, hash)`. Two
encodes of the same password give different hashes because of the random salt, so hashes
are never compared directly. Hashing is one-way: nobody, including the admin, can read a
password back. That is why a forgotten password must be **reset**, never "sent".

**Forgot password flow** (`account` package):

1. `/forgot-password`: the user enters a username or email.
2. `PasswordResetService.requestReset` looks the account up. If it exists, is enabled and
   has an email, it creates a **256-bit random token** (`SecureRandom`), stores only its
   **SHA-256 hash** with a **30-minute expiry**, deletes older tokens for that user, and
   sends the link `APP_BASE_URL/reset-password?token=...`.
3. The page always shows the same message ("If an account matches..."), so an attacker
   cannot use it to discover which usernames or emails exist (account enumeration).
4. `/reset-password?token=...` checks the token is known, unused, unexpired and its
   account enabled. The new password must follow `PasswordPolicy` and be typed twice.
   It is BCrypt-hashed and the token is marked **used**, so the link works only once.

| Design decision | Reason |
|---|---|
| Store a hash of the token, not the token | A leaked database cannot be used to reset accounts |
| SHA-256 (not BCrypt) for the token | The token is long and random, so it cannot be guessed; a fast hash allows direct lookup |
| Link built from `app.base-url`, not the request's Host header | Stops host-header injection (a forged Host would email victims a link to an attacker's site) |
| Expiry, single use, newest link only | Limits how long a stolen email link is useful |
| Same message for known and unknown accounts | No account enumeration |
| Pages are public, CSRF still on | Users who forgot their password are not logged in, but forms still need tokens |

**Email delivery.** `PasswordResetNotifier` has two implementations, chosen with
`app.mail.enabled`:
* `ConsolePasswordResetNotifier` (dev, tests): prints the email with the link in the
  IntelliJ Run console so the feature can be demonstrated without a mail server. Tokens
  must normally never be logged, so this class is development-only.
* `EmailPasswordResetNotifier` (prod): sends a real email with Spring's `JavaMailSender`,
  configured with `SPRING_MAIL_HOST/PORT/USERNAME/PASSWORD`. It never logs the link.

**My account** (`/account`): a logged-in user can update their email and change their
password. Changing it requires the current password and deletes any outstanding reset links.
The username always comes from the authenticated `Principal`, never from the form, so
users can only change their own account.

---

## 12. Known limitations / possible improvements

* `ddl-auto=update` creates the schema automatically; a real production system would use
  versioned migrations (Flyway or Liquibase).
* No customer self-service booking page yet – the JSON availability API is the starting point for one.
* No account lockout or rate limit on login and forgot-password requests (failures are logged only).
* The API uses the session login. A public API would normally use tokens (e.g. OAuth2/JWT).
* Pagination would be needed for very large customer lists.
