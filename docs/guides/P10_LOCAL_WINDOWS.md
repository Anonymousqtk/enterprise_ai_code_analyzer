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
