# Hướng dẫn nghiệm thu P04 – Catalog Management (Windows / VS Code)

## Mục tiêu
Mở trang Catalog Management, tạo loại danh mục `PROGRAMMING_LANGUAGE`, thêm giá trị `JAVA`, sửa tên, vô hiệu hóa giá trị, rồi kiểm tra người dùng không đủ quyền bị từ chối.

## Bước 1 – Cập nhật mã P04
Tại terminal trong VS Code:
```powershell
git fetch origin
git switch --track origin/feat/p04-database-catalog
```
Nếu nhánh local đã tồn tại: `git switch feat/p04-database-catalog`; `git pull --ff-only`.

## Bước 2 – Khởi động 4 dịch vụ
Ở 4 terminal riêng trong VS Code:
1. `./scripts/dev/start-keycloak.ps1` (Keycloak :8180)
2. `./scripts/dev/start-rbac.ps1` (PostgreSQL :5434)
3. `./scripts/dev/start-backend.ps1` (Spring Boot :8080; tự bật profile oidc,rbac và chạy Flyway V3)
4. `./scripts/dev/start-frontend.ps1` (React :5173)

Không xóa Docker volume hoặc tạo lại database đã dùng để test P03.

## Bước 3 – Đăng nhập và lấy mã tổ chức
Mở http://127.0.0.1:5173/#identity, đăng nhập tài khoản bạn đã gán `ORG_OWNER` ở P03.

Chạy:
```powershell
python scripts/dev/local_rbac.py show
```
Sao chép **Organization ID** được in ra. Đây là UUID của tổ chức, không phải Project ID hoặc Subject.

## Bước 4 – Thử chức năng chính
Mở http://127.0.0.1:5173/#catalog hoặc bấm menu **Catalog Management**.

1. Nhập Organization UUID, bấm **Tải danh mục**. Lần đầu danh sách sẽ trống.
2. Nhập Code `PROGRAMMING_LANGUAGE`, Name `Programming Languages` rồi bấm **Thêm loại danh mục**.
3. Chọn loại vừa tạo. Nhập Code `JAVA`, Name `Java`, bấm **Thêm giá trị**.
4. Giá trị `JAVA` phải hiện trong bảng. Bấm **Sửa**, đổi tên thành `Java SE`, lưu.
5. Xem cột version tăng từ `0` lên `1`; mã `JAVA` giữ nguyên.
6. Bấm **Tắt**, xác nhận. Giá trị biến mất khỏi danh sách active, nhưng không bị xóa vật lý.
7. Kiểm tra không được tạo hai mã `JAVA` giống nhau trong cùng loại (API phải trả 409).
8. Với người dùng `ORG_MANAGER`, đọc được danh mục nhưng không được tạo hoặc sửa (403). Người dùng không có membership không được xem (403).

Các quyền được kiểm tra ở backend, không phải bằng nút bị ẩn trên giao diện.

## Lỗi thường gặp
- **401**: chưa đăng nhập Keycloak hoặc cookie phiên đã hết hạn.
- **403**: Subject/Issuer/membership của bạn không có `catalog:read` hoặc `catalog:manage` trong tổ chức. Xác nhận tài khoản là `ORG_OWNER` bằng P03; không tắt bảo mật.
- **404**: loại danh mục không tồn tại hoặc bị vô hiệu hóa.
- **409**: trùng mã danh mục, phiên bản dữ liệu cũ hoặc item đã bị vô hiệu hóa. Tải lại trước khi sửa.
- **Flyway migration lỗi**: xem log Spring Boot, KHÔNG xóa dữ liệu P03 để sửa.
- **Menu nhảy về Overview**: chắc chắn đang dùng branch P04 mới và đã `git pull --ff-only`; router P04 nhận diện `#catalog` cả lúc click và lúc load trang.

## Dừng và nghiệm thu
Dừng backend/frontend bằng Ctrl+C. Dừng Docker sau khi test nếu cần, không xóa volume:
```powershell
docker compose --env-file .local/rbac/db.env -f compose.rbac.yml down
docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml down
```

Đây là bài thử localhost; chỉ hoàn tất nghiệm thu khi bạn thao tác thành công trong phiên đăng nhập thật. P05 chưa triển khai.
