# P07 – Hướng dẫn nghiệm thu Source Explorer trên Windows

## Bước 1 – Lấy mã mới
```powershell
git fetch origin
git switch --track origin/feat/p07-source-explorer
```
Nếu nhánh đã tồn tại: `git switch feat/p07-source-explorer`, `git pull --ff-only`.

## Bước 2 – Chạy lại P06/P07 mà không xóa dữ liệu
Ở 4 terminal VS Code riêng:
1. `./scripts/dev/start-keycloak.ps1`
2. `./scripts/dev/start-rbac.ps1`
3. `./scripts/dev/start-backend.ps1` — tự chạy Flyway V7
4. `./scripts/dev/start-frontend.ps1`

KHÔNG dùng `docker compose down -v`; không xóa `.local/source-quarantine`. P07 đọc trực tiếp snapshot P06 đã upload.

## Bước 3 – Xem Source Explorer
Đăng nhập qua `http://127.0.0.1:5173/#identity`; mở `http://127.0.0.1:5173/#explorer`.
1. Chọn Organization và Project đúng từ P05 (có thể nhập UUID thủ công).
2. Chọn snapshot P06 đã upload từ danh sách.
3. Bấm **Lập chỉ mục snapshot**. Sau khi xử lý, xem Files, Lines, Languages, References.
4. Mở cây thư mục, chọn một file Java (nếu ZIP có Java). Xem số dòng, import và số khai báo.
5. Bấm lại nút lập chỉ mục: không tạo bản chỉ mục trùng. Tải lại trang bằng F5 vẫn thấy dữ liệu.
6. Bấm Code Analysis: trang P06 upload vẫn hoạt động như cũ.

## Test bảo mật
- Viewer thuộc đúng Project có thể **xem index đã tạo**, nhưng POST lập chỉ mục bị từ chối 403.
- Owner/Developer có `source:import` trong đúng Project có thể tạo index.
- Người không đăng nhập nhận 401; người ở tổ chức khác hoặc Project không còn active nhận 403.
- Nếu source file bị thay đổi ngoài PostgreSQL, SHA-256 không khớp phải báo 409, không tạo chỉ mục.
- P07 chỉ trả metadata: không có API xem/đọc toàn bộ source. Chỉ mục không chạy build, mã độc hoặc AI.

## Khả năng hiện tại
P07 nhận diện ngôn ngữ theo đuôi tệp, đếm dòng và khai báo theo mẫu lexical, và tìm tham chiếu import / manifest mức tham khảo; **không** tạo Java AST thực, dependency graph đã giải quyết phiên bản hoặc findings. Các chức năng này thuộc P08–P17. 
