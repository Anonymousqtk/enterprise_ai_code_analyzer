# P03: Hướng dẫn kiểm thử phân quyền trên Windows + VS Code

P03 kế thừa P02 đăng nhập OIDC, bổ sung PostgreSQL thật để lưu vai trò, quyền và phạm vi tổ chức/dự án. **Không có admin mặc định trong database**. Bạn cần tạo quyền quản trị ban đầu sau khi đăng nhập.

## A. Chuẩn bị
- Docker Desktop đang chạy
- Java JDK 21, Maven, Node.js 22, Python 3.12+, Git và VS Code
- Repository đã tải và cập nhật branch `feat/p03-rbac-authorization`

Trong terminal ở thư mục repository:
```powershell
git fetch origin
git switch --track origin/feat/p03-rbac-authorization
```
Nếu branch local đã tồn tại: `git switch feat/p03-rbac-authorization`, `git pull --ff-only`.

## B. Khởi động 4 dịch vụ (4 terminal VS Code)
1. Terminal 1: `./scripts/dev/start-keycloak.ps1` (Keycloak localhost :8180)
2. Terminal 2: `./scripts/dev/start-rbac.ps1` (PostgreSQL localhost :5434)
3. Terminal 3: `./scripts/dev/start-backend.ps1` (Spring Boot localhost :8080). Script tự phát hiện database P03 và bật cả `oidc,rbac`; Flyway tự tạo bảng IAM.
4. Terminal 4: `./scripts/dev/start-frontend.ps1` (React localhost :5173).

Bạn không phải tự nhập DB password hoặc OIDC client secret. Các file mật khẩu được sinh riêng trong `.local/`, bị Git bỏ qua.

## C. Tạo quyền chủ sở hữu lần đầu
1. Mở **http://127.0.0.1:5173/#identity**, bấm Đăng nhập với OIDC.
2. Dùng tài khoản `atlas-tester` từ `python scripts/dev/local_idp.py show`.
3. Sau khi đăng nhập, tại trang Identity & Login tìm trường **Subject** (thường là UUID dài). Sao chép giá trị đó.
4. Mở terminal khác, chạy (đổi phần chữ trong dấu ngoặc kép thành Subject thật):
```powershell
python scripts/dev/local_rbac.py bootstrap --subject "SUBJECT_VUA_COPY"
```
5. Chạy `python scripts/dev/local_rbac.py show`; sao chép **Organization ID**.
6. Truy cập **http://127.0.0.1:5173/#access**, nhập Organization ID và bấm **Xem phân quyền**.
7. Ma trận **Role × Authority** và danh sách thành viên sẽ được tải từ PostgreSQL; tài khoản của bạn có `ORG_OWNER`.

Lệnh `bootstrap` chỉ chạy trực tiếp từ terminal Docker trên máy phát triển, không có API bootstrap công khai. Không đưa dữ liệu test/secret lên repository hoặc production.

## D. Kiểm thử phân quyền
- **Không đăng nhập** → trang ma trận báo chưa đăng nhập, API trả 401.
- **Đăng nhập nhưng chưa bootstrap role** → API trả 403.
- **ORG_OWNER** → xem matrix, xem members, cấp role qua form.
- **Member project-scoped** → chỉ được `project:read` cho project được cấp; không được xem ma trận tổ chức nếu thiếu `role:read`.
- **Revoke ORG_OWNER cuối cùng** → API từ chối HTTP 409, không tự khóa tổ chức.
- **Tổ chức khác / Project UUID không thuộc tổ chức** → không được truy cập.

Muốn tạo người dùng thứ hai: vào Keycloak admin localhost :8180, tạo tài khoản và đăng nhập tài khoản đó để lấy Subject. Sau đó chạy `python scripts/dev/local_rbac.py provision --subject "SUBJECT_THU_2"`; lệnh chỉ provision identity, **không cấp quyền**. Dùng tài khoản ORG_OWNER trên UI để cấp role cho Subject thứ hai.

## E. Kiểm tra API nhanh
```powershell
# Các route công khai vẫn hoạt động:
Invoke-RestMethod http://127.0.0.1:8080/actuator/health
# Với browser đã đăng nhập, ma trận chạy qua cookie HttpOnly và CSRF.
# Kiểm thử tự động có PostgreSQL Testcontainers:
mvn -f backend/pom.xml clean verify
```

## F. Lỗi thường gặp
- Lỗi `mvn not recognized`: cài Maven và đưa `bin` vào PATH, mở lại terminal. Maven không được tự cài bởi script.
- PostgreSQL port 5434 đã dùng: kiểm tra container/dịch vụ cũ; không đổi riêng cổng mà không sửa URL JDBC trong script.
- Backend không chạy: kiểm tra thứ tự Keycloak → PostgreSQL → Backend. `start-backend.ps1` phải hiển thị profile `oidc,rbac`.
- Lỗi Flyway: xem log backend, không xóa bảng IAM/đổi schema bằng tay.
- API trả 401: xác nhận đăng nhập từ cùng host `127.0.0.1`; tránh dùng `localhost` khác hostname.
- API trả 403: kiểm tra Subject, issuer, Organization ID, role assignment, cờ `active`; đây là lỗi quyền, không bỏ kiểm tra.
- `IllegalArgumentException: Principal has not been provisioned`: chạy `provision` cho subject cần cấp trước.
- Không thấy org sau bootstrap: chạy `show` để lấy UUID chính xác, refresh trang.
- Nếu profile `oidc` đang chạy từ P02, dừng backend bằng Ctrl+C rồi chạy lại script sau khi PostgreSQL sẵn sàng.

## G. Dừng
Ctrl+C ở backend/frontend; với Docker:
```powershell
docker compose --env-file .local/rbac/db.env -f compose.rbac.yml down
docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml down
```
Không chạy `down -v` trừ khi muốn **xóa dữ liệu thử**. PostgreSQL lưu dữ liệu trong named volume.

## Giới hạn an toàn
Chỉ phát triển trên máy cá nhân. Keycloak, PostgreSQL dùng HTTP và tài khoản thử. Kết quả CI xác nhận logic phân quyền trên DB test; nghiệm thu browser với IdP thật và phê duyệt vận hành/backup/tenant vẫn cần kiểm tra riêng trước production.
