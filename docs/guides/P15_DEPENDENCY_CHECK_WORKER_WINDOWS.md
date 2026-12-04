# OWASP Dependency-Check – chạy trực tiếp từ Java Analysis (Windows)

**Trạng thái: P15 adapter/worker đang kiểm thử, chưa nghiệm thu.**
Không phải scan code Java/SQL. Công cụ chỉ quét thành phần phụ thuộc có trong snapshot
(pom.xml, Gradle manifest/lock, JAR/WAR/EAR); không thực thi Maven/Gradle hoặc tải dependency.

## 1. Chuẩn bị Docker Desktop và ảnh đã phê duyệt

Từ PowerShell tại root repository:

```powershell
docker version
docker pull owasp/dependency-check:12.1.6
$image = docker image inspect --format '{{index .RepoDigests 0}}' owasp/dependency-check:12.1.6
$image
```

Chỉ dùng digest image đã kiểm duyệt; tag số phiên bản trên chỉ là ví dụ, không là cam kết
đó là phiên bản mới nhất. Cần chọn tag tương thích với bộ dữ liệu CVE.

## 2. Cơ sở dữ liệu NVD phải tồn tại trước khi scan

Worker của platform sử dụng `--network=none` và `--noupdate`.
Không có cơ chế tải CVE trong lần scan. Chuẩn bị cơ sở dữ liệu bằng công việc cập nhật
**riêng**, trên môi trường tin cậy có kết nối Internet và kiểm soát API key NVD.
Tham khảo tài liệu chính thức:
https://dependency-check.github.io/DependencyCheck/data/index.html
https://dependency-check.github.io/DependencyCheck/data/cacheh2.html

Trên Windows, copy toàn bộ thư mục data đã cập nhật về một đường dẫn cục bộ,
ví dụ `C:\SecurityData\owasp-dependency-check`. File
`odc.mv.db` phải tồn tại tại thư mục đó. H2 có thể cần ghi file lock nên thư mục
phải có quyền đọc/ghi cho Docker Desktop. Không dùng cache không rõ nguồn gốc;
không để hai worker dùng chung database H2 cùng lúc.

## 3. Bật worker trong terminal khởi động backend

```powershell
$env:P10_DEPENDENCY_CHECK_ENABLED = "true"
$env:P10_DEPENDENCY_CHECK_IMAGE = $image
$env:P10_DEPENDENCY_CHECK_DATA_DIR = "C:\SecurityData\owasp-dependency-check"
.\scripts\dev\start-backend.ps1
```

Không ghi NVD API key vào source code hoặc biến cấu hình của worker; quá trình quét
không yêu cầu key vì sử dụng database đã chuẩn bị.

## 4. Quét trực tiếp

1. Vào Java Analysis → Công cụ phân tích → OWASP Dependency-Check.
2. Chọn tổ chức, dự án và snapshot đã lập chỉ mục P07 (trên JavaParser AST).
3. Chọn **Quét dependency artifacts từ snapshot**.
4. Nhấn **Chạy OWASP Dependency-Check**.
5. Xem trạng thái, số artifact thực sự được đưa vào và findings/CVE trong mục lịch sử.

Nếu snapshot chỉ có `.java` và không có dependency artifacts, trạng thái phải là
`BLOCKED / NO_DEPENDENCY_ARTIFACTS`, không phải PASS với 0 cảnh báo.

Nếu thiếu image hoặc CVE DB: nút quét bị vô hiệu, lý do hiển thị cụ thể; người dùng
vẫn có thể chọn **Nhập báo cáo JSON có sẵn** (phương án thay thế cũ).

## 5. Phạm vi và an toàn

- Worker chỉ được bật qua cấu hình operator. Không tự pull image, update NVD, chạy build script
  hoặc truy cập mạng trong quá trình quét.
- Docker image ghim SHA-256, root filesystem read-only, không đặc quyền,
  giới hạn CPU/RAM/thời gian; source snapshot được xác minh SHA-256 và chỉ mount read-only.
- `SUCCEEDED_LIMITED` nghĩa engine chạy xong với dependency artifacts đầu vào, **không**
  chứng nhận đầy đủ thư viện transitives, SBOM, NVD freshness, hoặc mã nguồn an toàn.
- Không cộng findings P15 vào độ bao phủ Java/P10; không bắt đầu P11.
- Chỉ lưu CVE, dependency filename, severity; không lưu raw report hay source snippets.
- Lỗi `DEPENDENCY_ENGINE_EXIT_n` cần đối chiếu bản CLI và database; không tự gán 0 findings.

Tài liệu CLI chính thức:
https://dependency-check.github.io/DependencyCheck/dependency-check-cli/arguments.html
