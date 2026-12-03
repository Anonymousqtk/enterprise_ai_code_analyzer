# P08 – Hướng dẫn nghiệm thu Plugin Center (Windows / VS Code)

## 1. Cập nhật nhánh (không xóa dữ liệu cũ)
```powershell
git fetch origin
git switch --track origin/feat/p08-plugin-center-sandbox
```
Nếu nhánh đã có trên máy: `git switch feat/p08-plugin-center-sandbox` và `git pull --ff-only`.

## 2. Bật bốn dịch vụ theo cách cũ
Ở bốn terminal riêng:
```powershell
./scripts/dev/start-keycloak.ps1
./scripts/dev/start-rbac.ps1
./scripts/dev/start-backend.ps1
./scripts/dev/start-frontend.ps1
```
Backend Flyway V8 tạo permission, plugin registry và run audit; không xóa snapshot P06 hay index P07. Giữ nguyên Docker volume và `.local/source-quarantine`.

## 3. Nghiệm thu mặc định (an toàn, không chạy container)
- Đăng nhập Owner tại `http://127.0.0.1:5173/#identity`.
- Mở `http://127.0.0.1:5173/#plugins` hoặc chọn **Plugin Center**.
- Chọn Organization ID, Project ID và snapshot đã được lập chỉ mục P07.
- Xác nhận registry có `ATLAS Metadata Coverage Probe`, version `1.0.0`, capability `INDEX_METADATA`.
- Trạng thái sandbox là `NOT READY` / `Disabled by default`.
- Bấm **Chạy metadata probe**. API 201 tạo lịch sử `BLOCKED / SANDBOX_DISABLED`; **không có code nào được chạy trên máy backend hoặc trong Docker**.
- Tải lại trang/F5: lịch sử run vẫn hiển thị. Viewer chỉ xem được registry/history, không thể POST; người không được cấp Project không thể GET.

## 4. Thử thực thi Docker probe tùy chọn (chỉ local, cần phê duyệt image)
Tài khoản quản trị viên phải chọn và kiểm tra một Docker Linux image Python tin cậy, pre-pull và ghi lại **digest SHA-256 chính xác**. P08 **không tự tải image** và không chấp nhận tag trần.
Ví dụ thao tác kiểm tra digest image đã được quản trị viên duyệt:
```powershell
docker pull python:3.12-alpine
docker image inspect --format '{{index .RepoDigests 0}}' python:3.12-alpine
```
Nếu đã xác minh digest và chính sách tổ chức cho phép, **dừng backend đang chạy** (Ctrl+C tại terminal backend), sau đó mở một terminal PowerShell mới ở thư mục gốc repo và chạy:
```powershell
./scripts/dev/start-p08-sandbox.ps1 -Image "<REPO@sha256:DIGEST_64_HEX_DA_XAC_MINH>" -ApproveTrustedImage
```
Script sẽ kiểm tra Docker daemon ở chế độ Linux, image có sẵn trên máy, chạy probe với đúng các giới hạn sandbox, sau đó mới khởi động backend với `P08_SANDBOX_ENABLED=true`. Không chạy đồng thời hai tiến trình backend trên cùng cổng 8080.

Nếu kiểm tra không đạt, script dừng và không tự tải image, không bật sandbox. Sau khi backend khởi động thành công, tải lại `/#plugins`, chạy metadata probe và xác nhận `PASS / METADATA_PROBE_OK` trong lịch sử.
Không copy nguyên placeholder. `P08_SANDBOX_IMAGE` phải khớp dạng `repo@sha256:64hex`, và image digest đó phải tồn tại local. Kết quả mong đợi: `PASS / METADATA_PROBE_OK` khi Docker chạy Linux container và image chứa Python; nếu Docker không khả dụng, ghi `BLOCKED / DOCKER_NOT_AVAILABLE`, không chạy thay bằng JVM.

## 5. Bài kiểm thử hồi quy
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Docker cần cho Testcontainers PostgreSQL. CI Chromium chỉ kiểm tra render của màn hình; CI không chạy Docker image thực hay chứng nhận isolation production.

## Ranh giới P08
Chỉ có **probe metadata cố định**, không có plugin Marketplace, chạy code người dùng, Java checker hay AI. P09 quản lý rules/policy, P10 mới có analyzer Java thực tế. Nếu bạn chưa chấp nhận sử dụng Docker image riêng thì nghiệm thu được workflow BLOCKED và registry ở local; không thể khẳng định PASS container.

## 6. Khắc phục khi chưa PASS
- `Docker CLI not found`: cài Docker Desktop và mở PowerShell mới.
- `Docker daemon is unavailable`: khởi động Docker Desktop.
- `requires a Linux Docker daemon`: chuyển Docker Desktop sang Linux containers.
- `Pinned image is not available locally`: image/digest chưa được cung cấp; người vận hành phải xác minh và chuẩn bị image trước.
- `Restricted P08 sandbox preflight failed`: kiểm tra image có Python, khả năng chạy non-root và các giới hạn tài nguyên; không nới quyền để ép chạy.
- `NOT READY` sau khi chạy script: kiểm tra đang xem đúng backend vừa khởi động; không để terminal backend cũ chiếm cổng.
- `BLOCKED / SANDBOX_DISABLED`: cấu hình không tới tiến trình backend; khởi động lại bằng script trên.
- `BLOCKED / IMAGE_NOT_PINNED`: image ref không đúng định dạng digest.
- `BLOCKED / DOCKER_NOT_AVAILABLE`: kiểm tra Docker daemon và quyền chạy Docker của tiến trình backend.

**Giới hạn xác minh:** preflight xác minh Python image chạy với các cờ sandbox đã cấu hình trên máy người vận hành, không chứng nhận sandbox production hay chạy Java analysis. ChatGPT/GitHub Actions không thể kiểm tra Docker Desktop hoặc cổng localhost trên máy người dùng.
