# Testing and debugging evidence

## 1. Automated tests

Run: right-click `src/test/java` → **Run 'All Tests'** (or `./mvnw test`).
Take a screenshot of the green test results for the submission.
The tests use an in-memory H2 database, so PostgreSQL does not need to be running.

Unit tests follow **Arrange – Act – Assert** and cover a normal, a boundary and an
invalid case for each rule. For example, party size uses 4 guests on a 4-seat table
(boundary, allowed) and 6 guests (invalid); start time uses 19:30 (last seating, allowed)
and 20:00 (rejected); a reset link uses 1 minute before expiry (valid) and the expiry
moment (rejected).

| Class | Type | What it proves |
|---|---|---|
| `BookingPolicyAndStatusTest` | Unit | Time slots, overlap maths, allowed status changes |
| `BookingServiceTest` | Unit (Mockito) | Booking created when table free; boundary cases (party = seats, 19:30 last seating); rejected when party too big, table taken, time passed, outside hours, table inactive; editing does not clash with itself; availability excludes busy tables |
| `PasswordResetServiceTest` | Unit (Mockito) | Only the token's hash is stored; unknown/disabled accounts get no email; valid token changes the BCrypt hash and works only once; expired token rejected (boundary) |
| `CustomerCrudIntegrationTest` | Integration (MockMvc + H2) | Create, update, delete through HTTP; validation errors shown and nothing saved; duplicate email rejected; unknown id → 404 page |
| `SecurityIntegrationTest` | Integration (MockMvc + H2) | Browser redirected to login, API client gets 401; real BCrypt login works / wrong password fails; STAFF blocked from admin pages and deletes; CSRF required; security headers; forgot-password pages and `/actuator/health` are public |
| `BookingPagesIntegrationTest` | Integration (MockMvc + H2) | **Regression test for the "New booking" 500 error**: the booking form renders; submitting it creates a booking; double booking and empty form show errors |
| `BookingApiIntegrationTest` | Integration (MockMvc + H2) | REST contract: 200/201/204/404; 400 for missing fields, unknown customer, party too big, double booking, bad time format (nothing saved); STAFF can read but gets 403 on POST; no CSRF token → 403 |
| `PasswordResetFlowIntegrationTest` | Integration (MockMvc + H2) | Forgot password → link → new password → login works and old password fails; link cannot be reused; unknown user gets same message and no email; mismatched/weak password rejected; change password needs the current password |

## 2. Manual test plan (browser)

Fill in the **Result** column while testing, and screenshot the important ones.

| # | Test | Steps | Expected | Result |
|---|---|---|---|---|
| 1 | Login required | Open `/bookings` while logged out | Redirected to login page | |
| 2 | Wrong password | Log in as admin with a wrong password | "Incorrect username or password"; WARN in log | |
| 3 | Create booking | Staff → New booking, valid data | Redirect to booking sheet for that day, green message | |
| 4 | Required fields | Submit empty booking form | Error under each required field; nothing saved | |
| 5 | Party too big | 6 guests on a 4-seat table | "Table X only seats 4 people" | |
| 6 | Double booking | Book table 3 at 12:00, then table 3 at 13:00 same day | "already booked from 12:00 to 13:30" | |
| 7 | Back-to-back | Then book table 3 at 13:30 | Saved | |
| 8 | Past time | Book today at a time already gone | "This time has already passed" | |
| 9 | Edit booking | Edit, change guests, save | Same row updated (same id), no duplicate | |
| 10 | Status flow | Seated → Completed | Badges change; no Edit button after seating | |
| 11 | Cancel frees table | Cancel a booking, book the same slot again | Second booking saved | |
| 12 | Session state | Go to next day, open Customers, return to Bookings | Same day still shown | |
| 13 | Customer validation | Email `abc`, phone `xyz` | Field errors | |
| 14 | Duplicate email | Add a customer with an existing email | "already exists" error | |
| 15 | Search | Search customers for part of a name | Matching customers only | |
| 16 | Delete protected | Admin deletes a customer with bookings | Refused with message | |
| 17 | Staff restrictions | As staff, open `/users` and `/tables/new` | 403 page | |
| 18 | Admin tables | As admin add table 8; try adding table 8 again | Second attempt: "already exists" | |
| 19 | Inactive table | Mark a table inactive | Not offered in booking form | |
| 20 | Unknown record | Open `/bookings/999999/edit` | Friendly 404 page | |
| 21 | Bad URL | Open `/bookings/abc/edit` | 400 page | |
| 22 | Disable account | Admin disables `staff`; log in as staff | Login refused | |
| 23 | Logout | Click Log out, press browser Back, click a link | Must log in again | |
| 24 | XSS attempt | Customer name `<script>alert(1)</script>` | Shown as plain text, no alert | |
| 25 | CSRF | In browser dev tools remove the `_csrf` hidden input, submit | 403 | |
| 26 | Forgot password | Log out → "Forgot your password?" → enter `staff` | Back on login page with "If an account matches..." message; Run console shows a **DEV EMAIL** block with a link | |
| 27 | Reset password | Open the link from the console, enter a new password twice | "Your password has been changed"; log in with the new password works, old one fails | |
| 28 | Link used twice | Open the same link again | "invalid, has expired or has already been used" | |
| 29 | Unknown account | Forgot password for `nobody` | Same message as test 26, but no DEV EMAIL in the console | |
| 30 | Hash in database | pgAdmin: `SELECT token_hash, expires_at, used_at FROM password_reset_token;` | Only a 64-character hash, never the token in the link; `used_at` filled after test 27 | |
| 31 | Change password | Click your username (top right) → change password with a wrong current password, then the right one | Error, then "Password changed" | |
| 32 | API in browser | Logged in, open `http://localhost:8080/api/bookings` | JSON list | |

## 3. API tests with the IntelliJ HTTP Client (`http/booking-api.http`)

Start the app, open `http/booking-api.http` and click **Run All Requests in File**.
Requests 1–3 log in like a browser and pick up the CSRF token. The rest run the API
contract, and each request has a check that shows ✔ or ✘ in the results.

| # | Request | Expected |
|---|---|---|
| 4 | GET `/api/bookings` | 200, JSON array |
| 5 | POST valid booking | 201, generated `id`, `Location` header |
| 6 | GET `/api/bookings/{id}` | 200 |
| 7 | PUT new time and party size | 200, updated values |
| 9 | POST with missing fields | 400 + `fieldErrors` |
| 10 | POST with `customerId` 999999 | 400 |
| 11 | POST 9 guests on a 4-seat table | 400 |
| 12 | POST overlapping time | 400 "already booked" |
| 13 | POST `"startTime": "lunchtime"` | 400 |
| 14 | GET id 999999 | 404 |
| 15 | DELETE | 204 |
| 16 | GET the deleted id | 404 |

After the run, check pgAdmin: the invalid requests saved nothing, and the test booking
is gone after request 15. In Postman you can also use **Basic Auth** (`staff` /
`Staff12345`) for GET requests. POST/PUT/DELETE also need ADMIN and a CSRF token.

## 4. Debugging log

Record real problems you met while building and how you solved them; examiners look for
this. Use the IntelliJ debugger (breakpoint in `BookingService.checkTableIsFree`, step
through, inspect `sameDay`), the Run console logs, and pgAdmin queries.

| Date | Problem / symptom | How I investigated | Cause | Fix |
|---|---|---|---|---|
| 24 Nov | App stopped at start-up; Run console showed a Hibernate `JdbcEnvironmentInitiator` stack trace | Read the stack trace, found the first `Caused by:` line | Database username/password did not match my local PostgreSQL | Set the correct credentials for my machine |
| 11 Dec | **New booking** page showed the 500 "Something went wrong" page: "An error happened during template parsing (template: booking/form.html)" | Other forms worked, so the problem was specific to `booking/form.html`. Followed the `Caused by:` chain in the console to the root cause: *"Instantiation of new objects and access to static classes or parameters is forbidden in this context (template: booking/form – line 4, col 7)"* | Line 4 passes a page title to the layout fragment: `head(${... 'New booking' ...})`. Thymeleaf 3.1 blocks the word `new` inside fragment parameters as a security measure (it could create Java objects) | Changed the title to `'Add booking'`, added a comment in the template, and added `BookingPagesIntegrationTest`, which renders the page. The earlier tests never rendered this page, which is why the bug got through |
| | | | | |

Useful pgAdmin queries:
```sql
SELECT b.id, b.booking_date, b.start_time, t.table_number, c.full_name, b.status
FROM booking b
JOIN cafe_table t ON t.id = b.table_id
JOIN customer c ON c.id = b.customer_id
ORDER BY b.booking_date, b.start_time;

SELECT username, email, role, enabled, left(password_hash, 7) AS hash_prefix FROM app_user;  -- shows $2a$10$ = BCrypt

SELECT id, user_id, left(token_hash, 12) AS hash_start, expires_at, used_at FROM password_reset_token;
```

The dev profile prints the SQL Hibernate runs (`spring.jpa.show-sql=true`). For parameter
values too, uncomment the `logging.level.org.hibernate.orm.jdbc.bind` line in
`application-dev.properties`.
