# PawCare Clinic – Requirements, Edge Cases & Non-Goals

## System Baseline
- `TODAY` = `PAWCARE_TODAY` (default `2026-12-20`).
- Kennel types & pricing:
  - `SMALL`: 200,000 VND / night
  - `LARGE`: 250,000 VND / night
- Capacity limit: **max 4 `BOOKED` stays per `checkInDate` per `kennelType`** (`SMALL` and `LARGE` counted independently).
- Initial sample data (`database/init.sql`): 22 stays (#1–#22), notably:
  - `#1` Milo (`SMALL`, `2026-12-25`, 2 nights, 400,000, `BOOKED`)
  - `#2` Bong (`SMALL`, `2026-12-22`, 3 nights, 600,000, `BOOKED`)
  - `#3` Lucky (`LARGE`, `2026-12-20`, 2 nights, 500,000, `BOOKED`)
  - `#4` Kiki (`SMALL`, `2026-12-28`, 1 night, 200,000, `CANCELLED`)
  - `#5` Max (`LARGE`, `2026-12-15`, 2 nights, 500,000, `COMPLETED`, `completed_date = 2026-12-17`)
  - `#6`–`#9`: 4 `SMALL` `BOOKED` stays on `2026-12-26` (full `SMALL` capacity on `2026-12-26`).
  - `#10` Tom (`SMALL`, `2026-12-24`, 2 nights, 400,000, `BOOKED`, `reschedule_count = 2`, `total_fee = 60000`)
  - `#16` Pi (`SMALL`, `2026-12-17`, 2 nights, 400,000, `BOOKED`, `reschedule_count = 1`, `total_fee = 60000`)
  - `#18` Mochi (`SMALL`, `2026-12-17`, 2 nights, 400,000, `COMPLETED`, `completed_date = 2026-12-19`, `total_fee = 60000`, `discount = 40000`, `final_amount = 420000`)
  - `#19` Bo (`LARGE`, `2026-12-18`, 1 night, 250,000, `COMPLETED`, `completed_date = 2026-12-19`, `final_amount = 250000`)

## Problem 1: Core Stay Management
- **List & Filter (`GET /api/stays?petName=&status=`):**
  - Sorted ascending by `id`.
  - `petName`: trim leading/trailing whitespace, case-insensitive substring match (`" milo "` matches `"Milo"`). Blank/null means no filter.
  - `status`: optional; if non-blank, must be `BOOKED`, `CANCELLED`, or `COMPLETED`; any other value → `400 {"error": "..."}`.
- **Create Stay (`POST /api/stays`):**
  - Inputs: `petName` (non-blank), `ownerName` (non-blank), `kennelType` (`SMALL` or `LARGE`), `checkInDate` (`YYYY-MM-DD`, strict calendar date, `>= TODAY`), `nights` (integer `1..30`). Any violation → `400`.
  - Capacity check: if `count(checkInDate, kennelType, BOOKED) >= 4` → `409`.
  - `totalPrice = pricePerNight * nights`, `status = BOOKED`, `rescheduleCount = 0`, `totalFee = 0`, `discount = 0`, `finalAmount = 0`. Returns `201`.
- **Cancel Stay (`POST /api/stays/{id}/cancel`):**
  - Not found → `404`.
  - Status `CANCELLED` or `COMPLETED` → `409`.
  - Sets `status = CANCELLED` (row preserved in MySQL). Returns `200`.

## Problem 2: Reschedule Stay & History
- **Reschedule (`POST /api/stays/{id}/reschedule`):**
  - Not found → `404`.
  - Status != `BOOKED` → `409`.
  - `rescheduleCount >= 2` → `409` (3rd reschedule blocked).
  - `newDate`: strict `YYYY-MM-DD`, `>= TODAY`, and `!= stay.checkInDate` → otherwise `400`.
  - `daysBefore = ChronoUnit.DAYS.between(TODAY, stay.checkInDate)`:
    - `< 0`: past check-in date → `409`.
    - `>= 3`: fee = `0`.
    - `1` or `2`: fee = `Math.round(totalPrice * 0.15)` (integer).
    - `0`: fee = `Math.round(totalPrice * 0.30)` (integer).
  - Capacity check on `newDate` for `stay.kennelType` (`BOOKED`): if `>= 4` → `409`.
  - Updates `checkInDate = newDate`, `rescheduleCount += 1`, `totalFee += fee`.
  - Persists `RescheduleLog(stayId, oldDate, newDate, daysBefore, fee, rescheduledAt=TODAY)`.
  - Response `200`: `{ stay, fee, history }`.
- **Reschedule History (`GET /api/stays/{id}/reschedule-history`):**
  - Not found → `404`. Returns ordered list of `RescheduleLog` for that stay (`200`).

## Problem 3: Complete Stay (Loyalty Code) & Daily Report
- **Complete Stay (`POST /api/stays/{id}/complete`):**
  - Not found → `404`.
  - Status != `BOOKED` → `409`.
  - Check-in date not reached yet (`checkInDate > TODAY`) → `409`.
  - `loyaltyCode` (optional, trimmed):
    - Null/blank → `discount = 0`.
    - `"PAW10"`: requires `nights >= 2`, otherwise `400`. `discount = min(100_000, Math.round(totalPrice * 0.10))`.
    - Any other code → `400`.
  - `finalAmount = totalPrice + totalFee - discount`, `status = COMPLETED`, `completedDate = TODAY`. Persisted in MySQL, returns `200`.
  - Once `COMPLETED`, cancel and reschedule both return `409`.
- **Daily Report (`GET /api/reports/daily?date=YYYY-MM-DD`):**
  - Missing/blank or invalid strict `YYYY-MM-DD` → `400`.
  - Capacity for `date` (`BOOKED` stays with `checkInDate == date`):
    - `SMALL`: `used`, `available = max(0, 4 - used)`, `capacity = 4`
    - `LARGE`: `used`, `available = max(0, 4 - used)`, `capacity = 4`
  - Revenue for `date` (`COMPLETED` stays with `completedDate == date`):
    - `completedCount`
    - `grossRevenue` (sum of `totalPrice`)
    - `totalRescheduleFee` (sum of `totalFee`)
    - `totalDiscount` (sum of `discount`)
    - `netRevenue` (sum of `finalAmount`)

## Non-Goals (Out of Scope)
- Multi-night overlap capacity (capacity is strictly per `checkInDate` per `kennelType` as specified).
- Authentication / user accounts / role-based access control.
- Automated email/SMS notifications or payment gateway integration.
