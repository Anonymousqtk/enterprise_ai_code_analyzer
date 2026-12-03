# P05 – Kiểm thử Organization & Project Management trên Windows

## Mục tiêu
Từ tài khoản ORG_OWNER P03, truy cập trang Projects, mở tổ chức P03/P04 đã có, tạo một dự án mới, sửa thông tin, vô hiệu hóa dự án và kiểm tra các trường hợp không đủ quyền.

## 1. Cập nhật mã từ GitHub
Trong VS Code PowerShell, tại thư mục dự án:
```powershell
git fetch origin
git switch --track origin/feat/p05-organizations-projects
```
Nếu đã có local branch: `git switch feat/p05-organizations-projects`, sau đó `git pull --ff-only`. Đừng chạy nhầm trên main.

## 2. Chạy các dịch vụ
Ở bốn terminal VS Code riêng:
1. `./scripts/dev/start-keycloak.ps1` – Keycloak (127.0.0.1:8180)
2. `./scripts/dev/start-rbac.ps1` – PostgreSQL (127.0.0.1:5434)
3. `./scripts/dev/start-backend.ps1` – Java API (127.0.0.1:8080). Flyway tự chạy V4 trên dữ liệu P03/P04.
4. `./scripts/dev/start-frontend.ps1` – React (127.0.0.1:5173)

**Không xóa volume PostgreSQL**: các tổ chức, membership và catalogs từ P03/P04 phải được giữ nguyên.

## 3. Đăng nhập và mở Projects
Đăng nhập tại **http://127.0.0.1:5173/#identity** bằng user đã có ORG_OWNER. Tiếp theo mở **http://127.0.0.1:5173/#projects** hoặc bấm menu **Projects**.

Trang **Không gian làm việc** tự tải danh sách tổ chức mà tài khoản của bạn có `organization:read` ở phạm vi tổ chức. Trường hợp không thấy tổ chức cũ, chạy `python scripts/dev/local_rbac.py show` và nhập Organization ID ở ô nhập thủ công. Nếu gặp 403, đối chiếu Subject đã bootstrap ở P03, không tắt bảo mật.

## 4. Các ca test chính
1. Chọn Organization cũ – phải thấy danh sách dự án, gồm Project ID từ P03 nếu còn active.
2. Nhập tên `Project P05 Demo`, mô tả `Test workspace lifecycle` → **Tạo dự án**. Danh sách xuất hiện project mới với UUID thực và phiên bản 0.
3. Bấm **Sửa**, đổi tên thành `Project P05 Demo Updated` → **Lưu**. Version tăng từ 0 lên 1.
4. Bấm **Tắt** → xác nhận. Project không còn trong danh sách active, nhưng bản ghi PostgreSQL vẫn giữ trạng thái inactive.
5. Thử **Đổi tên tổ chức** bằng tài khoản ORG_OWNER. ID tổ chức không thay đổi; role và catalogs P04 vẫn thuộc tổ chức đó.
6. Đăng nhập ORG_MANAGER: xem org và tạo/sửa dự án được, nhưng không đổi tên tổ chức (403).
7. Đăng nhập user chỉ có VIEWER của một Project: GET `/api/v1/organizations/{orgId}/projects/{projectId}` được 200; GET list và tạo project bị từ chối 403.
8. Truy cập bằng user thuộc tổ chức khác: không được xem hoặc sửa dự án bên kia (403).
9. Truy cập khi chưa đăng nhập: 401.
10. Dùng phiên bản cũ để cập nhật: 409; đừng ghi đè dữ liệu của người khác.

## 5. Kiểm thử tự động
```powershell
mvn -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Maven sử dụng PostgreSQL Testcontainers; Docker phải hoạt động. Có thể xem artifact screenshots của P05 trong GitHub Actions.

## 6. Bảo mật và phạm vi
Tạo tổ chức mới bằng API không được mở trong P05, vì đây là thao tác bootstrap chủ sở hữu yêu cầu quy trình phê duyệt. Tổ chức hiện có vẫn được quản lý qua Owner. Phân công thành viên sử dụng chức năng P03 Role & Permissions (đã nghiệm thu); P05 tái sử dụng membership, không lập bảng quyền trùng.

Dự án bị deactivate sẽ không cho project-scoped viewer truy cập qua P03 gate. Chưa có khôi phục dự án và chưa có lưu trữ source ở P05; P06 là bước sau. Đây là môi trường thử nghiệm localhost, chưa chứng minh khả năng production.

## 7. Dừng
Ctrl+C frontend/backend. Nếu cần dừng container, `docker compose --env-file .local/rbac/db.env -f compose.rbac.yml down` và `docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml down`. Không dùng `down -v` nếu muốn giữ dữ liệu.
