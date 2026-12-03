# P09 – Nghiệm thu Rule & Policy Center trên Windows

## 1. Chuyển nhánh
```powershell
git fetch origin
git switch --track origin/feat/p09-rule-policy-center
```
Nếu đã có nhánh local: `git switch feat/p09-rule-policy-center` và `git pull --ff-only`.

## 2. Khởi động
Giữ nguyên dữ liệu PostgreSQL, Docker volumes và source quarantine.
Khởi động Keycloak và PostgreSQL theo P08, không reset database.
Chạy backend cổng 8080 và frontend cổng 5173 bằng:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Mỗi lệnh ở một terminal riêng. Flyway V9 tự chạy khi backend khởi động với profile RBAC.
P09 không cần Docker sandbox để quản lý rules. Nếu muốn tiếp tục kiểm thử Metadata Probe P08, sử dụng script `start-p08-sandbox.ps1` **thay cho** `start-backend.ps1` (không chạy hai backend đồng thời).

## 3. Nghiệm thu màn hình
- Đăng nhập Owner tại `http://127.0.0.1:5173/#identity`.
- Mở `http://127.0.0.1:5173/#policies` hoặc menu Rule & Policy Center.
- Chọn Organization và Project đã dùng P08.
- Xác nhận có năm Java rule và không có thông báo đã quét source.
- Chọn **+ Tạo hồ sơ mới**, nhập tên và nhấn **Tạo hồ sơ**.
- Chọn hồ sơ vừa tạo trong danh sách, thay đổi bật/tắt và severity, nhấn **Lưu phiên bản mới**.
- Chọn lại hồ sơ và xem lịch sử v2/v1.
- Kiểm tra với Viewer: xem được nhưng không lưu được.
- Xác nhận Plugin Center P08 vẫn hoạt động bình thường.

## 4. Kiểm thử terminal
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Backend integration tests cần Docker daemon để chạy Testcontainers PostgreSQL.
Chỉ nghiệm thu khi UI + test thực tế đạt; không suy đoán PASS từ trạng thái trên GitHub.

## 5. Điều kiện chuyển P10
P09 được chấp nhận khi profile/revision hoạt động, permission và tenant isolation đúng, migration + regression tests đạt. Không chạy Java analyzer hoặc tuyên bố phát hiện security issue ở P09.
