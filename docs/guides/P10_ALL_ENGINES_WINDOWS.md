# P10 — Cấu hình toàn bộ engine Java trên Windows

**Trạng thái P10:** CHƯA NGHIỆM THU. Không bắt đầu P11. Không đánh đồng engine
đã cài với số file đã quét, khả năng phát hiện lỗ hổng hay độ bao phủ 100%.

## 1. Hai engine có thể chạy thử bổ sung ngay từ source

| Engine | Điều kiện | Phạm vi |
|---|---|---|
| JavaParser AST | Có sẵn | 5 heuristic giới hạn |
| PMD | Docker + digest + P10_PMD_ENABLED | Source-only correctness/design/performance, không có taint toàn chương trình |
| Checkstyle | Docker JRE digest + JAR Checkstyle -all.jar và SHA-256 | Naming, convention, layout, style; **không thay thế security** |
| Semgrep CE | Docker digest + ruleset P10 cục bộ | Ba quy tắc Java minh họa về SQL nối chuỗi, Runtime.exec, ECB; **không phải Semgrep Pro** |

### Cập nhật source

```powershell
git switch feat/p10-java-analysis
git pull --ff-only origin feat/p10-java-analysis
```

Khởi động Docker Desktop Linux containers. Tất cả lệnh `$env:` và
`./scripts/dev/start-backend.ps1` phải ở **cùng PowerShell terminal**.
Nếu backend cũ vẫn chạy, dừng bằng Ctrl+C.

### A. Semgrep Community Edition

```powershell
docker pull semgrep/semgrep:1.185.0
.\scripts\dev\setup-p10-source-engines.ps1 -EnableSemgrep
.\scripts\dev\start-backend.ps1
```

Script `setup-p10-source-engines.ps1` **không tự pull** nếu không cấp
`-ApproveImagePull`. Nó kiểm tra Docker và image digest, sau đó thiết lập
`P10_SEMGREP_ENABLED=true` và `P10_SEMGREP_IMAGE` trong terminal hiện tại.
Quy tắc được đóng gói từ
`config/java-analysis/P10_SEMGREP_JAVA_RULES.yml` và dùng offline;
không sử dụng `--config auto` hay registry mạng.

### B. Checkstyle

Tải bản `checkstyle-14.5.0-all.jar` từ
https://github.com/checkstyle/checkstyle/releases/tag/checkstyle-14.5.0
sau khi kiểm tra provenance và checksum release; đặt tại
`C:\CodeTools\checkstyle-14.5.0-all.jar` (ví dụ).
Bản Checkstyle JAR phải được người quản trị phê duyệt trước khi mount vào
container, vì đây là phần mềm sẽ được chạy trong worker.

```powershell
docker pull eclipse-temurin:21-jre
.\scripts\dev\setup-p10-source-engines.ps1 `
    -EnableCheckstyle `
    -CheckstyleJar "C:\CodeTools\checkstyle-14.5.0-all.jar"
.\scripts\dev\start-backend.ps1
```

Để bật cả hai cùng một terminal:

```powershell
.\scripts\dev\setup-p10-source-engines.ps1 `
    -EnableSemgrep -EnableCheckstyle `
    -CheckstyleJar "C:\CodeTools\checkstyle-14.5.0-all.jar"
.\scripts\dev\start-backend.ps1
```

Các image phải được ghim bằng digest `@sha256:...`. JAR được SHA-256
trong cấu hình; thay đổi file JAR sẽ khiến worker không sẵn sàng.

### C. Thử trên Dashboard

Mở http://127.0.0.1:5173/#java-analysis, đăng nhập người có quyền
`plugin:run`, chọn snapshot đã lập chỉ mục P07 và có ít nhất một file .java.
Trong mục engine chọn nút **Chạy Checkstyle** hoặc **Chạy Semgrep**.
Mỗi engine có lịch sử riêng, trạng thái SUCCEEDED/FAILED/TIMED_OUT, mã
rule và vị trí file/dòng. Thông tin này không tự động làm AST hay PMD
thành COMPLETE.

Nếu nút bị vô hiệu:
- DISABLED: chưa bật biến môi trường trong terminal backend;
- IMAGE_DIGEST_REQUIRED: image không ghim theo SHA-256;
- IMAGE_NOT_LOCAL: Docker chưa chạy hoặc digest chưa được tải vào máy;
- TRUSTED_JAR_REQUIRED / JAR_HASH_MISMATCH: thiếu JAR Checkstyle hoặc hash không khớp;
- Snapshot không có Java: tải file `docs/fixtures/p10/P10GoldenFixture.java`
  tại P06, lập chỉ mục P07, chọn snapshot đó.

## 2. Engine cần điều kiện khác (chưa thể tự bật bằng một nút)

| Engine | Trạng thái và điều kiện còn thiếu | Việc triển khai tiếp |
|---|---|---|
| SpotBugs | Chưa tích hợp; **cần .class bytecode và classpath hợp lệ** | Worker build cách ly, có chấp thuận thực thi Maven/Gradle, sau đó SpotBugs report |
| Find Security Bugs | Chưa tích hợp; plugin chạy **trên SpotBugs** | Cùng worker bytecode, version/plugin checksum, kiểm thử lỗ hổng mẫu |
| CodeQL | Chưa tích hợp; phải xác minh **điều khoản license cho repository/usage**, Java DB/build mode | Agent/CLI trong worker được phê duyệt, query pack, SARIF, source-to-sink traces |
| SonarQube | Chưa tích hợp; cần server/URL, authentication token, edition, scanner + chất lượng classpath | Connector tới server, đồng bộ Quality Gate và findings (không gửi token ra UI) |
| OpenRewrite | Chưa tích hợp; sinh patch/refactor, **không phải scanner bảo mật** | Recipe pin, patch preview, test/dry-run, yêu cầu duyệt trước khi sửa |
| OWASP Dependency-Check | Thuộc P15; còn phải quản lý advisory database, SBOM và network | Không lấy tín hiệu dependency để tuyên bố P10 đã hoàn thành |
| CycloneDX SBOM | Thuộc P15; cần dependency graph/build context | Chỉ dùng như đầu vào/vết kiểm toán khi P15 được triển khai |

Semgrep CE và Checkstyle không thay thế SpotBugs, CodeQL hay các kiểm tra
bảo mật yêu cầu xác minh thủ công.

## 3. Quality Gate

- Không cho chạy source code người dùng bên trong Spring Boot JVM.
- Không tự download dependency/build script trong worker nguồn không đáng tin cậy.
- Bật engine chỉ khi administrator tự phê duyệt image, jar và digest.
- Mọi lỗi chạy/parse/report phải được hiển thị; không có PASS giả.
- Kết quả file từ report không được hiểu là bằng chứng toàn bộ file đã quét.
- P10.5 chỉ được đóng sau khi có kiểm thử nhiều engine, độ bao phủ thật,
  license/compliance, UI, performance, bảo mật và nghiệm thu của chủ dự án.

Official documentation: https://checkstyle.org/ ;
https://semgrep.dev/products/community-edition ;
https://spotbugs.github.io/ ;
https://codeql.github.com/docs/ ;
https://docs.sonarsource.com/sonarqube-server/ ;
https://docs.openrewrite.org/
