# P06 – Hướng dẫn nghiệm thu Secure Source Ingestion trên Windows

## 1. Checkout P06
Trong terminal VS Code tại thư mục dự án:
```powershell
git fetch origin
git switch --track origin/feat/p06-secure-source-ingestion
```
Nếu đã có nhánh local: `git switch feat/p06-secure-source-ingestion`; `git pull --ff-only`.

## 2. Start 4 services
Giữ nguyên PostgreSQL/Keycloak P03-P05, không reset volume:
1. `./scripts/dev/start-keycloak.ps1`
2. `./scripts/dev/start-rbac.ps1`
3. `./scripts/dev/start-backend.ps1` – Flyway V5/V6 chạy tự động
4. `./scripts/dev/start-frontend.ps1`

## 3. Login, choose project
Mở http://127.0.0.1:5173/#identity và đăng nhập user ORG_OWNER đã test. Mở http://127.0.0.1:5173/#analysis hoặc menu New Analysis. Chọn Organization ID và Project ID đã được tạo ở P05. Để xem lại UUID test, chạy:
```powershell
python scripts/dev/local_rbac.py show
```
Project phải đang active. Developer có role đúng project cũng có thể import; Viewer không có quyền import.

## 4. Test three local inputs
- **Snippet:** chọn Snippet, Name `Hello.java`, Code `public class Hello {}` → Tiếp nhận snapshot.
- **File:** tạo `Hello.java` bằng VS Code rồi chọn Tệp/ZIP → upload. File tối đa 20 MiB.
- **ZIP:** tạo ZIP nhỏ chỉ chứa file `src/Hello.java` và `README.md` (không đưa thư mục .git). Chọn ZIP và upload.

Mỗi lần thành công phải có snapshot UUID, SHA-256 64 hex, số byte và trạng thái **QUARANTINED**. Trạng thái này nghĩa là dữ liệu đã lưu, KHÔNG phải đã scan hoặc có findings.

## 5. Test GitHub công khai
Chọn GitHub public. Nhập `owner`, `repository` và **commit SHA đủ 40 ký tự** của một repository công khai rất nhỏ (bản snapshot ZIP dưới 20 MiB). Không dùng branch `main`, không nhập access token và không nhập URL tuỳ ý. Backend chỉ tải archive khi được P03 cho phép `source:import`. Không thể test mạng trên máy không truy cập github.com/codeload.github.com.

## 6. Negative security tests
- User VIEWER chỉ có `project:read`: đọc danh sách snapshots được, POST bị 403.
- User không có role: HTTP 403; chưa đăng nhập: HTTP 401.
- Tổ chức khác hoặc Project UUID không thuộc tổ chức: HTTP 403.
- ZIP chứa `../secret.txt` hoặc tên đường dẫn tuyệt đối: HTTP 400.
- ZIP nén nhỏ nhưng sau giải nén vượt 100 MiB, hoặc hơn 2000 entries: HTTP 400.
- File/snippet lớn hơn 20 MiB: request bị từ chối.
- Repository GitHub dùng tên host hay SHA không hợp lệ: HTTP 400.
- Các source chỉ được cách ly; không có nút Run Analyzer.

## 7. Verify tests
```powershell
mvn -B -ntp -f backend/pom.xml clean verify
npm ci --prefix frontend
npm run --prefix frontend check
npm run --prefix frontend test
```
Docker phải chạy để Testcontainers dùng PostgreSQL. Kết quả Chrome desktop/mobile có tại Actions P06.

## Security limitation
P06 mới lưu dữ liệu test trong thư mục local .local/source-quarantine, PostgreSQL giữ metadata; snapshot P06 cũ vẫn có BYTEA, chưa có object storage mã hóa hay lifecycle TTL. Chỉ dùng mã nguồn demo/không bí mật trong môi trường này; không dùng source doanh nghiệp, secrets hoặc repo private thật. Chính sách lưu trữ mã hóa và malware scanning cần được phê duyệt trước production.

## Nếu ZIP báo HTTP 400
P06 hiển thị lý do an toàn do backend trả về như **Too many ZIP entries**, **ZIP expansion limit exceeded**, **Unsafe archive path component**, **Duplicate ZIP path**, **Invalid or encrypted ZIP archive**, hoặc **ZIP signature required**. Nếu không có chi tiết, kiểm tra DevTools > Network > POST `.../sources/upload` > Response, nhưng **không gửi mã nguồn hoặc nội dung ZIP có bí mật**.

Tạo ZIP nhỏ bằng PowerShell từ 2 tệp demo tại thư mục dự án:
```powershell
New-Item -ItemType Directory -Force .\\p06-zip-demo | Out-Null
Set-Content .\\p06-zip-demo\\Hello.java 'public class Hello {}'
Set-Content .\\p06-zip-demo\\README.md 'P06 demo'
Compress-Archive -Path .\\p06-zip-demo -DestinationPath .\\p06-zip-demo.zip -Force
```
Upload `p06-zip-demo.zip`. Kết quả mong đợi: HTTP 201 và trạng thái QUARANTINED. Nếu ZIP dự án thực có >2000 tệp/entry hoặc nén >20 MiB thì hệ thống sẽ chủ động từ chối theo giới hạn P06; không tăng giới hạn hoặc tắt kiểm tra mà chưa duyệt chính sách.

## Lưu trữ sau nâng cấp P06
- ZIP/file/snippet/GitHub tối đa **20 MiB**; ZIP giải nén được kiểm tra tối đa **100 MiB / 2.000 mục** mà không bung ra ổ đĩa.
- Source mới nằm trong `.local/source-quarantine` (gitignored), PostgreSQL chỉ ghi metadata, SHA-256, key file và audit; snapshot cũ không mất.
- Không đổi hoặc xóa thư mục này giữa các lần chạy, vì mất file sẽ khiến metadata không còn nội dung tương ứng.
- Chưa có worker, object storage mã hóa, quota theo tenant, lifecycle TTL, chống virus hay cơ chế phục hồi khi crash giữa file move và DB commit. Không dùng cho mã nguồn bí mật của doanh nghiệp.
