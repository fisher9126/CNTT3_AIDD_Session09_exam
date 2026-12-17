# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Nguyễn Quang Huy
- **Lớp:** CNTT3
- **Link repository GitHub:** https://github.com/fisher9126/CNTT3_AIDD_Session09_exam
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
$ curl "http://localhost:8080/api/stays?petName=%20milo%20"
[{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"BOOKED","rescheduleCount":0,"totalFee":0,"discount":0,"finalAmount":0,"completedDate":null}]

$ curl -i "http://localhost:8080/api/stays?status=UNKNOWN"
HTTP/1.1 400
Content-Type: application/json
{"error":"Invalid status: must be BOOKED, CANCELLED, or COMPLETED"}

$ curl -i -X POST http://localhost:8080/api/stays/1/cancel
HTTP/1.1 200
Content-Type: application/json
{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"status":"CANCELLED","rescheduleCount":0,"totalFee":0,"discount":0,"finalAmount":0,"completedDate":null}

$ curl -i -X POST http://localhost:8080/api/stays/4/cancel
HTTP/1.1 409
Content-Type: application/json
{"error":"Only BOOKED stays can be cancelled"}
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
$ curl -i -X POST http://localhost:8080/api/stays/2/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-29"}'
HTTP/1.1 200
Content-Type: application/json
{"stay":{"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"status":"BOOKED","rescheduleCount":1,"totalFee":90000,"discount":0,"finalAmount":0,"completedDate":null},"fee":90000,"history":[{"id":1,"stayId":2,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"rescheduledAt":"2026-12-20"}]}

$ curl -i -X POST http://localhost:8080/api/stays/3/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-23"}'
HTTP/1.1 200
Content-Type: application/json
{"stay":{"id":3,"petName":"Lucky","ownerName":"Le Thu Ha","kennelType":"LARGE","checkInDate":"2026-12-23","nights":2,"totalPrice":500000,"status":"BOOKED","rescheduleCount":1,"totalFee":150000,"discount":0,"finalAmount":0,"completedDate":null},"fee":150000,"history":[{"id":2,"stayId":3,"oldDate":"2026-12-20","newDate":"2026-12-23","daysBefore":0,"fee":150000,"rescheduledAt":"2026-12-20"}]}

$ curl -i -X POST http://localhost:8080/api/stays/10/reschedule -H "Content-Type: application/json" -d '{"newDate":"2026-12-29"}'
HTTP/1.1 409
Content-Type: application/json
{"error":"Maximum reschedule limit (2) reached"}

$ curl "http://localhost:8080/api/stays/2/reschedule-history"
[{"id":1,"stayId":2,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"rescheduledAt":"2026-12-20"}]
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
$ curl -i -X POST http://localhost:8080/api/stays/14/complete -H "Content-Type: application/json" -d '{"loyaltyCode":"PAW10"}'
HTTP/1.1 200
Content-Type: application/json
{"id":14,"petName":"Rex","ownerName":"Do Anh Khoa","kennelType":"LARGE","checkInDate":"2026-12-16","nights":5,"totalPrice":1250000,"status":"COMPLETED","rescheduleCount":0,"totalFee":0,"discount":100000,"finalAmount":1150000,"completedDate":"2026-12-20"}

$ curl -i -X POST http://localhost:8080/api/stays/13/complete -H "Content-Type: application/json" -d '{"loyaltyCode":"PAW10"}'
HTTP/1.1 400
Content-Type: application/json
{"error":"Loyalty code PAW10 requires at least 2 nights"}

$ curl "http://localhost:8080/api/reports/daily?date=2026-12-19"
{"date":"2026-12-19","smallCapacity":{"used":1,"available":3,"capacity":4},"largeCapacity":{"used":1,"available":3,"capacity":4},"completedCount":2,"grossRevenue":650000,"totalRescheduleFee":60000,"totalDiscount":40000,"netRevenue":670000}

$ curl "http://localhost:8080/api/reports/daily?date=2026-12-26"
{"date":"2026-12-26","smallCapacity":{"used":4,"available":0,"capacity":4},"largeCapacity":{"used":0,"available":4,"capacity":4},"completedCount":0,"grossRevenue":0,"totalRescheduleFee":0,"totalDiscount":0,"netRevenue":0}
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
