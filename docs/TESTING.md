# Testing and debugging evidence

## 1. Automated tests

Run: right-click `src/test/java` → **Run 'All Tests'** (or `mvn test`).
Take a screenshot of the green test results for the submission.

| Class | Type | What it proves |
|---|---|---|
| `BookingPolicyAndStatusTest` | Unit | Time slots, overlap maths, allowed status changes |
| `BookingServiceTest` | Unit (Mockito) | Booking created when table free; rejected when party too big, table taken, time passed, outside hours, table inactive; editing does not clash with itself; availability excludes busy tables |
| `CustomerCrudIntegrationTest` | Integration (MockMvc + H2) | Create, update, delete through HTTP; validation errors shown and nothing saved; duplicate email rejected; unknown id → 404 page |
| `SecurityIntegrationTest` | Integration (MockMvc + H2) | Redirect to login; real BCrypt login works / wrong password fails; STAFF blocked from admin pages and deletes; CSRF required; security headers present; API with Basic auth and JSON errors |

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

## 3. Postman tests (JSON API)

Authorization tab → **Basic Auth**, username `staff`, password `Staff12345`.

| Request | Expected |
|---|---|
| `GET http://localhost:8080/api/availability?date=<tomorrow>&time=12:00&partySize=2` | 200, JSON list of free tables |
| Same request with no auth | 401 |
| `...&time=12:15...` | 400 `{"error": "Bookings start every 30 minutes ..."}` |
| `...&date=tomorrow...` | 400 `{"error": "Expected parameters ..."}` |

## 4. Debugging log

Record real problems you met while building and how you solved them; examiners look for
this. Use the IntelliJ debugger (breakpoint in `BookingService.checkTableIsFree`, step
through, inspect `sameDay`), the Run console logs, and pgAdmin queries.

| Date | Problem / symptom | How I investigated | Cause | Fix |
|---|---|---|---|---|
| | | | | |
| | | | | |

Useful pgAdmin queries:
```sql
SELECT b.id, b.booking_date, b.start_time, t.table_number, c.full_name, b.status
FROM booking b
JOIN cafe_table t ON t.id = b.table_id
JOIN customer c ON c.id = b.customer_id
ORDER BY b.booking_date, b.start_time;

SELECT username, role, enabled, left(password_hash, 7) AS hash_prefix FROM app_user;  -- shows $2a$10$ = BCrypt
```

To see the SQL Hibernate runs, uncomment the `logging.level.org.hibernate.SQL` lines in
`application-dev.properties`.
