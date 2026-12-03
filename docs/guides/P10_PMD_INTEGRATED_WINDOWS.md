# P10.2 — PMD tích hợp trong Java Analysis (Windows)

Trạng thái: TÍCH HỢP THỬ NGHIỆM. Chưa nghiệm thu Docker trên máy người dùng và chưa hoàn thành Quality Gate P10.

## 1. Cập nhật mã nguồn

```powershell
git switch feat/p10-java-analysis
git pull --ff-only origin feat/p10-java-analysis
```

Đảm bảo Docker Desktop ở chế độ Linux, PostgreSQL, Keycloak đang chạy. Dừng backend cũ trước khi khởi động lại để tránh trùng cổng 8080. Không xóa database hoặc snapshot đã có.

## 2. Chuẩn bị image PMD (quản trị viên phê duyệt)

```powershell
docker pull pmdcode/pmd:7.29.0
$image = docker image inspect --format '{{index .RepoDigests 0}}' pmdcode/pmd:7.29.0
$image
```

Chỉ tiếp tục khi output có định dạng pmdcode/pmd@sha256:... và đã kiểm tra provenance. Không chạy từ tag :latest. Docker daemon có quyền cao, chỉ bật ở môi trường local phát triển đáng tin cậy.

## 3. Bật worker đúng Terminal khởi động backend

```powershell
$env:P10_PMD_ENABLED = "true"
$env:P10_PMD_IMAGE = $image
./scripts/dev/start-backend.ps1
```

Flyway V13 tạo bảng lưu PMD engine runs và findings. Worker không có mạng, image digest pin, không pull tự động, chạy non-root, rootfs chỉ đọc, bỏ Linux capabilities, giới hạn CPU, RAM, PIDs, 180 giây. Chỉ mount source được staging để đọc; không build hoặc thực thi source của người dùng.

## 4. Chạy trên Dashboard P10

1. Mở http://127.0.0.1:5173/#java-analysis và đăng nhập Owner.
2. Chọn Organization / Project / snapshot chứa file .java đã index P07 (không phải ZIP toàn C#).
3. Kéo xuống PMD — Kiểm tra Java chuyên sâu hơn.
4. Bấm Phân tích bằng PMD; xem kết quả, lịch sử, danh sách rule + file/dòng.
5. Lượt chạy thành công vẫn cần kiểm tra file evidence; PMD JSON có thể chỉ hiển thị file có findings.

Nếu cấu hình sai, Docker không hoạt động, timeout hoặc báo cáo không hợp lệ, hệ thống phải lưu FAILED/TIMED_OUT, không được tuyên bố full coverage.

## API

- GET /api/v1/organizations/{org}/projects/{project}/java-analysis/pmd/config
- POST /api/v1/organizations/{org}/projects/{project}/java-analysis/pmd/runs
  body: {"snapshotId":"UUID"}; yêu cầu CSRF và plugin:run
- GET /api/v1/organizations/{org}/projects/{project}/java-analysis/pmd/runs
- GET /api/v1/organizations/{org}/projects/{project}/java-analysis/pmd/runs/{id}/findings

## Giới hạn

- PMD chưa gắn vào quy tắc của Policy P09 hoặc main Java AST run. Không cộng số rule PMD vào executedRules của AST.
- Chưa có worker độc lập chuẩn production, classpath đầy đủ, CodeQL, SpotBugs, taint, SARIF merge, baseline và đo độ bao phủ từng file độc lập.
- PMD thử nghiệm không phải bằng chứng toàn bộ mã Java đã được kiểm tra và không đủ đóng P10.
- P11 chỉ bắt đầu sau khi P10.5 được người dùng nghiệm thu.

Official PMD CLI: https://pmd.github.io/pmd/pmd_userdocs_cli_reference.html
Official PMD reporting: https://pmd.github.io/pmd/pmd_userdocs_report_formats.html
