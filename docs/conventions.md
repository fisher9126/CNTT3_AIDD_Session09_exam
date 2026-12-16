# PawCare Clinic – Project Conventions

## 1. Tech Stack & Ports
- **Backend:** Java 17, Spring Boot 3.3.5, Gradle, Spring Data JPA, MySQL 8 (`localhost:8080`).
- **Frontend:** React 18, Vite 5 (`localhost:5173`), proxying `/api` to `http://localhost:8080`.
- **Database:** `pawcare_db` on MySQL 8 (`utf8mb4_unicode_ci`).

## 2. Naming & Code Structure
- All new files, classes, methods, fields, and DB columns must use meaningful English names.
- Backend package layout under `com.pawcare`:
  - `entity/`: JPA entities (`Stay`, `RescheduleLog`, `KennelType`, `StayStatus`)
  - `repository/`: Spring Data JPA repositories (`StayRepository`, `RescheduleLogRepository`)
  - `dto/`: Request/Response records or classes
  - `exception/`: `ApiException` and `GlobalExceptionHandler`
  - `service/`: Business logic (`StayService`, `ReportService`, `DateParser`)
  - `controller/`: REST controllers (`HealthController`, `StayController`, `ReportController`)

## 3. Verifiable Engineering Rules
1. **System Date (`TODAY`):** Always read from `@Value("${pawcare.today:2026-12-20}")` (bound to env `PAWCARE_TODAY`). Never call `LocalDate.now()` in business logic.
2. **Strict Date Parsing:** All date inputs (`YYYY-MM-DD`) must be parsed with `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)` so invalid calendar dates like `2026-02-31` are rejected with HTTP `400`.
3. **Uniform Error Format:** Every `400`, `404`, and `409` response must return JSON `{ "error": "<clear message>" }`.
4. **Transactional Integrity:** Multi-step mutations (`create`, `cancel`, `reschedule`, `complete`) must be `@Transactional`.
5. **Security & Repo Hygiene:**
   - Never open, print, or commit `.env`.
   - Never modify `sample-agent.diff`.
   - Never commit `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.
   - Keep `database/init.sql` compatible with the 9 required sample stays.
