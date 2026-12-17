# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** (Điền họ và tên của bạn)
- **Lớp:** (Điền lớp của bạn)
- **Link repository GitHub:** (Điền link repository GitHub của bạn)
- **Hệ điều hành:** macOS
- **Phiên bản Java, Gradle, Node:** Java 17.0.18 (Corretto 17), Gradle 9.8.1, Node v22.18.0 (npm 10.9.3)

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
- Quy ước dự án: docs/conventions.md
- Đặc tả yêu cầu, trường hợp biên & phạm vi không làm: docs/requirements-and-edge-cases.md
- Kế hoạch triển khai theo từng bước có tiêu chí kiểm tra: docs/plan.md

Quy trình thực hiện:
1. Lưu commit baseline ban đầu của starter-kit (972174b).
2. Viết quy ước, đặc tả biên và kế hoạch trước khi chỉnh sửa mã nguồn (aaa4d2d).
3. Triển khai Backend Spring Boot + MySQL schema (69b6d92), Frontend React + Vite (32b1563), và bổ sung completed_date, kiểm tra checkInDate <= TODAY khi hoàn tất đơn, dữ liệu 22 đơn trong init.sql cùng bộ unit test JUnit 5 (148d07a).
4. Kiểm chứng bằng `gradle test` (6/6 tests passed) và `npm run build` (built in 271ms).
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
[Kiểm chứng bằng JUnit 5 - StayAndReportServiceTest (gradle test: 6/6 passed)]
- listStays_trimsPetNameAndRejectsInvalidStatus():
  + Input: petName=" milo ", status="BOOKED" -> gọi StayRepository.search("milo", BOOKED)
  + Input: status="UNKNOWN" -> ApiException(400 BAD_REQUEST)
- createStay_checksCapacitySeparatelyPerKennelType():
  + Input: tạo đơn SMALL ngày 2026-12-26 khi đã có 4 đơn BOOKED SMALL -> ApiException(409 CONFLICT)
- cancelStay_blocksNonBookedAndNotFound():
  + Input: huỷ đơn #1 (BOOKED) -> status chuyển thành CANCELLED
  + Input: huỷ lại đơn #1 (CANCELLED) -> ApiException(409 CONFLICT)
  + Input: huỷ đơn #999 (không tồn tại) -> ApiException(404 NOT_FOUND)

[Lưu ý môi trường]: Máy hiện tại chưa cài MySQL 8 nên chưa chạy live curl với MySQL server.
Sau khi bật MySQL 8 và chạy `mysql -u root -p < database/init.sql` + `gradle bootRun`, chạy và dán thêm output thật của các lệnh sau:
  curl "http://localhost:8080/api/stays?petName=%20milo%20"
  curl -i "http://localhost:8080/api/stays?status=UNKNOWN"
  curl -i -X POST http://localhost:8080/api/stays/1/cancel
  curl -i -X POST http://localhost:8080/api/stays/4/cancel
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
[Kiểm chứng bằng JUnit 5 - StayAndReportServiceTest (gradle test: 6/6 passed)]
- rescheduleStay_calculatesFeesAndValidatesRules():
  + Đơn #1 (Milo, SMALL, 2026-12-25, totalPrice=400.000) đổi sang 2026-12-27 (daysBefore=5 >= 3) -> fee = 0, rescheduleCount = 1
  + Đơn #2 (Bong, SMALL, 2026-12-22, totalPrice=600.000) đổi sang 2026-12-29 (daysBefore=2) -> fee = 90.000 (15%)
  + Đơn #3 (Lucky, LARGE, 2026-12-20, totalPrice=500.000) đổi sang 2026-12-23 (daysBefore=0) -> fee = 150.000 (30%)
  + Ngày không hợp lệ "2026-02-31" -> ApiException(400 BAD_REQUEST)
  + Đơn #12 (Gau, 2026-12-18 < TODAY) -> ApiException(409 CONFLICT)
  + Đơn #10 (Tom, rescheduleCount=2) đổi lần 3 -> ApiException(409 CONFLICT)

[Lưu ý môi trường]: Sau khi bật MySQL 8 + Backend, chạy và dán thêm output thật của:
  curl -i -X POST http://localhost:8080/api/stays/1/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-27"}'
  curl -i -X POST http://localhost:8080/api/stays/2/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-29"}'
  curl -i -X POST http://localhost:8080/api/stays/3/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-23"}'
  curl -i -X POST http://localhost:8080/api/stays/10/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-29"}'
  curl "http://localhost:8080/api/stays/1/reschedule-history"
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
[Kiểm chứng bằng JUnit 5 - StayAndReportServiceTest (gradle test: 6/6 passed)]
- completeStay_validatesCheckInDateAndLoyaltyCode():
  + Đơn #1 (Milo, checkInDate=2026-12-25 > TODAY) hoàn tất sớm -> ApiException(409 CONFLICT)
  + Đơn #13 (Coco, 1 đêm) dùng PAW10 -> ApiException(400 BAD_REQUEST)
  + Đơn #3 (Lucky) dùng mã "BADCODE" -> ApiException(400 BAD_REQUEST)
  + Đơn #14 (Rex, 5 đêm, 1.250.000) dùng PAW10 -> discount = 100.000 (chạm trần), finalAmount = 1.150.000, completedDate = 2026-12-20, status = COMPLETED
- dailyReport_aggregatesCapacityAndCompletedDateRevenue():
  + Báo cáo ngày 2026-12-19 (đơn #18 Mochi + #19 Bo): smallCapacity=1/4 (trống 3), largeCapacity=1/4 (trống 3), completedCount=2, grossRevenue=650.000, totalRescheduleFee=60.000, totalDiscount=40.000, netRevenue=670.000
  + Ngày báo cáo rỗng "" -> ApiException(400 BAD_REQUEST)

[Lưu ý môi trường]: Sau khi bật MySQL 8 + Backend, chạy và dán thêm output thật của:
  curl -i -X POST http://localhost:8080/api/stays/14/complete -H "Content-Type: application/json" -d '{"loyaltyCode":"PAW10"}'
  curl -i -X POST http://localhost:8080/api/stays/13/complete -H "Content-Type: application/json" -d '{"loyaltyCode":"PAW10"}'
  curl "http://localhost:8080/api/reports/daily?date=2026-12-19"
  curl "http://localhost:8080/api/reports/daily?date=2026-12-26"
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `cancelStay` (dòng 9–11): xoá kiểm tra `if (stay.getStatus() != StayStatus.BOOKED)` | Cho phép huỷ lại đơn đã `CANCELLED` hoặc đã `COMPLETED` thay vì trả về HTTP `409 Conflict`, làm sai lệch trạng thái và doanh thu. Ví dụ: đơn `#5` (Max, `COMPLETED`, thực thu `500.000`) khi gọi `cancelStay(5L)` vẫn bị đổi thành `CANCELLED` (200 OK). | Giữ lại kiểm tra `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled"); }`. |
| 2 | `rescheduleStay` (dòng 27): `stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED)` | Đếm gộp cả chuồng `SMALL` và `LARGE` thay vì tách riêng theo loại chuồng. Ví dụ: ngày `2026-12-26` đã có 4 đơn `SMALL` (`#6`–`#9`: Su, Bi, Na, Xoai) và 0 đơn `LARGE`. Khi đổi đơn `#3` (Lucky, `LARGE`, `2026-12-20`) sang `2026-12-26`, hệ thống đếm `usedCapacity = 4` và chặn nhầm `409` dù `LARGE` còn trống 4/4 chỗ. | Đếm theo cả `kennelType`: `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)`. |
| 3 | `rescheduleStay` (dòng 32): `ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate)` (và thiếu kiểm tra `daysBefore < 0`, `newDate < TODAY`, `newDate == checkInDate`) | Tính số ngày báo trước giữa ngày cũ và ngày mới thay vì giữa `TODAY` (`2026-12-20`) và `checkInDate`, đồng thời không chặn đơn đã qua ngày nhận. Ví dụ: đơn `#3` (Lucky, `checkInDate = 2026-12-20`, `500.000`) đổi đúng ngày nhận sang `2026-12-25` đáng lẽ `daysBefore = 0` (phí 30% = `150.000`), nhưng mã lỗi tính `between(2026-12-20, 2026-12-25) = 5 >= 3` nên tính phí `0`; đơn `#12` (Gau, `2026-12-18 < TODAY`) vẫn đổi được thay vì bị chặn `409`. | Tính `long daysBefore = ChronoUnit.DAYS.between(today, stay.getCheckInDate());`, chặn `daysBefore < 0` bằng `409`, và chặn `newDate.isBefore(today)` hoặc `newDate.equals(stay.getCheckInDate())` bằng `400`. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
$ git log --oneline
148d07a (HEAD -> master) fix: add completed_date, check-in date validation, 22-stay init.sql, and unit tests
32b1563 feat(frontend): wire React UI to stays, reschedule, complete, and daily report APIs
69b6d92 feat(backend): implement stays, reschedule, complete, and daily report APIs
aaa4d2d docs: add project conventions, edge-case spec, and plan
972174b chore: initial starter-kit baseline

$ git diff --stat 972174b..HEAD
 docs/conventions.md                                |  27 ++
 docs/plan.md                                       |  29 ++
 docs/requirements-and-edge-cases.md                |  79 +++++
 pawcare-clinic/backend/build.gradle                |   1 +
 pawcare-clinic/backend/src/main/java/com/pawcare/controller/ReportController.java   |  24 ++
 pawcare-clinic/backend/src/main/java/com/pawcare/controller/StayController.java     |  64 ++++
 pawcare-clinic/backend/src/main/java/com/pawcare/dto/CompleteStayRequest.java       |   3 +
 pawcare-clinic/backend/src/main/java/com/pawcare/dto/CreateStayRequest.java         |   4 +
 pawcare-clinic/backend/src/main/java/com/pawcare/dto/DailyReportResponse.java       |  13 +
 pawcare-clinic/backend/src/main/java/com/pawcare/dto/RescheduleRequest.java         |   3 +
 pawcare-clinic/backend/src/main/java/com/pawcare/dto/RescheduleResponse.java        |   7 +
 pawcare-clinic/backend/src/main/java/com/pawcare/entity/KennelType.java             |  16 +
 pawcare-clinic/backend/src/main/java/com/pawcare/entity/RescheduleLog.java          |  81 +++++
 pawcare-clinic/backend/src/main/java/com/pawcare/entity/Stay.java                   | 162 +++++++++
 pawcare-clinic/backend/src/main/java/com/pawcare/entity/StayStatus.java             |   7 +
 pawcare-clinic/backend/src/main/java/com/pawcare/exception/ApiException.java        |  16 +
 pawcare-clinic/backend/src/main/java/com/pawcare/exception/GlobalExceptionHandler.java |  29 ++
 pawcare-clinic/backend/src/main/java/com/pawcare/repository/RescheduleLogRepository.java |   9 +
 pawcare-clinic/backend/src/main/java/com/pawcare/repository/StayRepository.java     |  25 ++
 pawcare-clinic/backend/src/main/java/com/pawcare/service/DateParser.java            |  28 ++
 pawcare-clinic/backend/src/main/java/com/pawcare/service/ReportService.java         |  60 ++++
 pawcare-clinic/backend/src/main/java/com/pawcare/service/StayService.java           | 227 ++++++++++++
 pawcare-clinic/backend/src/test/java/com/pawcare/service/StayAndReportServiceTest.java | 233 +++++++++++++
 pawcare-clinic/database/init.sql                   |  51 ++-
 pawcare-clinic/frontend/src/App.jsx                | 379 +++++++++++++++++++--
 pawcare-clinic/frontend/src/styles.css             |  42 ++-

Nhận xét phạm vi sửa:
- Chỉ sửa trong docs/, pawcare-clinic/database/init.sql, pawcare-clinic/backend/, pawcare-clinic/frontend/src/, và submission.md.
- Không sửa sample-agent.diff, không commit .env, backend/build/, backend/.gradle/, frontend/node_modules/, frontend/dist/.

$ npm run build (in pawcare-clinic/frontend/)
> pawcare-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming (1) index.htmltransforming (22) node_modules/react-dom/client.js✓ 31 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-cAE8GKPr.css    1.86 kB │ gzip:  0.74 kB
dist/assets/index-C55GL0ei.js   152.72 kB │ gzip: 48.69 kB
✓ built in 271ms
```
