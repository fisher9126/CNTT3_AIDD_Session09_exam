# PawCare Clinic – Implementation & Verification Plan

1. **Step 1 – Git Baseline & Environment Check (Done)**
   - Initialize Git in `starter-kit/`, verify `.env` is ignored by `.gitignore`, create baseline commit.
2. **Step 2 – Control Docs (Current)**
   - Write `docs/conventions.md`, `docs/requirements-and-edge-cases.md`, `docs/plan.md`.
   - Commit docs.
3. **Step 3 – Database & Backend**
   - Update `database/init.sql` to include new columns on `stays` (`reschedule_count`, `total_fee`, `discount`, `final_amount`) and `reschedule_logs` table while preserving all 9 sample stays.
   - Implement `KennelType`, `StayStatus`, `Stay`, `RescheduleLog`.
   - Implement `StayRepository`, `RescheduleLogRepository`.
   - Implement `ApiException`, `GlobalExceptionHandler` (`400`, `404`, `409` → `{"error": "..."}`).
   - Implement `DateParser`, `StayService`, `ReportService`, `StayController`, `ReportController`.
   - Compile and run unit/service tests (`gradle test`).
   - Commit backend + database changes.
4. **Step 4 – Frontend React + Vite**
   - Wire `frontend/src/App.jsx` (and `styles.css` if needed) to:
     - List & filter stays (`petName`, `status`)
     - Create stay form with validation error/success banners
     - Row actions: Cancel, Reschedule (inline/modal), View Reschedule History, Complete (with optional `loyaltyCode`)
     - Daily Report section (`SMALL`/`LARGE` capacity + 4 revenue metrics + `completedCount`)
   - Run `npm install` and `npm run build` to verify zero build errors.
   - Commit frontend changes.
5. **Step 5 – Live Verification & Submission**
   - Load `database/init.sql` into MySQL `pawcare_db`.
   - Start Backend (`PAWCARE_TODAY=2026-12-20`) and Frontend (`npm run dev`).
   - Run real API & UI verification covering all success and edge cases of Problems 1–3.
   - Write Problem 4 (`sample-agent.diff` critique) and real outputs into `submission.md`.
   - Verify `git status` is clean, `.env` and build/node_modules are untracked, and make final commit.
