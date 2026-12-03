# P10 – Chạy và nghiệm thu Java Analysis (Windows / VS Code)

## 1. Chuyển nhánh
```powershell
git fetch origin
git switch --track origin/feat/p10-java-analysis
```
Nếu nhánh local đã tồn tại, dùng `git switch feat/p10-java-analysis` và `git pull --ff-only`.

## 2. Khởi động dịch vụ
Giữ nguyên dữ liệu PostgreSQL, Docker volumes, snapshot P06, chỉ mục P07 và policy P09. Khởi động Keycloak, RBAC DB, backend và frontend bằng script `scripts/dev` hiện có, mỗi script một Terminal. Không chạy hai backend trên 8080.
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Flyway V10 tự tạo các bảng `java_analysis_run` và `java_analysis_finding`. P10 không cần chạy Docker image Python của P08 vì chỉ phân tích lexical Java; không chạy bất kỳ source tải lên nào.

## 3. Nghiệm thu
- Đăng nhập với tài khoản Owner Keycloak tại `http://127.0.0.1:5173/#identity`.
- Chọn menu **Java Analysis** hoặc `http://127.0.0.1:5173/#java-analysis`.
- Chọn Organization, Project cũ, snapshot chứa ít nhất một file `.java` đã được **index P07** và policy P09.
- Bấm **Chạy Java analysis**. Trạng thái `PARTIAL` là bình thường nếu policy bật rules chưa hỗ trợ, hoặc có Java file bỏ qua.
- Chọn một lần chạy trong bảng lịch sử, kiểm tra findings chi tiết: rule, severity, file path/line, evidence kind, LOW confidence.
- Reload trang, chọn lại lần chạy để xác nhận dữ liệu đã được persist.
- Đổi snapshot không chứa Java: không được tuyên bố complete scan, trạng thái PARTIAL với 0 file Java.
- Không dùng kết quả heuristic làm bằng chứng lỗ hổng đã được xác nhận.

## 4. Test
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Backend integration tests yêu cầu Docker Testcontainers. Nghiệm thu CI và UI thực tế trước khi chuyển P11.

## 5. Xác minh đã phân tích bao nhiêu (P10 Coverage Verification)

1. Cập nhật lại branch P10, khởi động lại backend để Flyway áp dụng **V11**. Không reset database.
2. Mở `http://127.0.0.1:5173/#java-analysis`, chọn Organization, Project, snapshot và Policy revision.
3. Nhấn **Chạy Java analysis** để tạo lượt mới. **Lượt V10 trước V11 sẽ có nhãn UNVERIFIED**, vì không có manifest file/rule; chúng không được tự động nâng cấp.
4. Chọn lượt mới ở lịch sử rồi xem **03 / COVERAGE VERIFICATION**:
   - `totalSnapshotFiles`: tổng file của chỉ mục P07.
   - `nonJavaFiles`: file ngoài Java, chưa thuộc phạm vi P10.
   - `expectedJavaFiles`: tổng Java theo P07.
   - `scannedFiles`: số file thực sự được xử lý.
   - `skippedFiles`: số file Java bị bỏ qua (nêu rõ lý do theo từng file).
   - `enabledRules` và `executedRules`: số quy tắc đang bật / có detector chạy.
5. Với Policy v1 có đủ 5 rule đang bật, P10 hiện mới có 3 detector. Kết quả đúng phải là `INCOMPLETE` và `3/5 rule`, dù `0 findings`.
6. Để kiểm thử trạng thái `VERIFIED_LIMITED`, vào P09 tạo revision mới, **tắt `JAVA_COMPLEX_METHOD` và `JAVA_RESOURCE_LEAK`**, giữ 3 rule hiện hỗ trợ, rồi chạy lại bằng revision đó. Chỉ khi tất cả file Java xử lý thành công mới xuất hiện `VERIFIED_LIMITED`.

API để kiểm tra bằng Developer Tools / Network:
```text
GET /api/v1/organizations/{orgId}/projects/{projectId}/java-analysis/runs/{runId}/coverage
```
API yêu cầu phiên đăng nhập và quyền Project; không nhập UUID từ tổ chức khác.

**Lưu ý:** `VERIFIED_LIMITED` không xác minh toàn bộ mã nguồn dự án, mọi ngôn ngữ, mọi quy tắc Java, hay lỗ hổng thực tế. Để khẳng định độ bao phủ rộng hơn, các giai đoạn sau cần analyzer AST, data-flow, cùng công cụ riêng cho C#, Python, JS/TS, SQL và dependency.

## 6. P10.1 Java AST – kiểm thử bộ phân tích nâng cấp

**Không triển khai P11 trước khi nghiệm thu toàn bộ P10.**

1. Tại VS Code / PowerShell:
   ```powershell
   git switch feat/p10-java-analysis
   git pull --ff-only origin feat/p10-java-analysis
   ```
2. Dừng backend cũ (Ctrl+C). Chạy lại `./scripts/dev/start-backend.ps1` để Flyway áp dụng V12;
   không xóa dữ liệu, không chạy hai backend cùng cổng 8080.
3. Mở `http://127.0.0.1:5173/#java-analysis`. Chọn **snapshot chứa Java**, không dùng ZIP C#
   không có file Java; P11 vẫn chưa được triển khai.
4. Chọn policy `Default Java Policy` với cả năm rule được bật. Chạy **lượt mới**
   (lượt cũ vẫn được gắn nhãn `p10-lexical-1.0`).
5. Trong History, kiểm tra analyzer version **`p10-ast-1.0`**. Mở Coverage:
   - Có 5/5 rule `EXECUTED` nếu policy bật cả 5 và có file phân tích được.
   - File parse lỗi phải là `SKIPPED_PARSE_ERROR`, run `PARTIAL`.
   - `VERIFIED_LIMITED` **chỉ** xác nhận các file Java và detector được hỗ trợ đã chạy;
     không phải công nhận code không có lỗi hay P10 đã nghiệm thu.
6. Findings: kiểm tra vị trí dòng, rule, mức độ và mô tả, không lưu literal bí mật.
   Thử kiểm tra code có nhánh điều kiện phức tạp và tạo `FileInputStream` không đóng.
7. Đối chiếu bộ test:
   ```powershell
   mvn -B -ntp -f backend/pom.xml clean verify
   npm run --prefix frontend check
   npm run --prefix frontend test
   ```
8. Checklist đóng P10 và các khoảng trống ngữ nghĩa còn lại: `docs/acceptance/P10_QUALITY_GATE.md`.

**Ranh giới bảo mật:** AST parser hiện chạy trong JVM backend với giới hạn dung lượng / số lượt
đồng thời, chưa phải worker cách ly. Không gửi mã nguồn không đáng tin cậy vào môi trường
production cho đến khi xác minh giới hạn tài nguyên và cách ly.
