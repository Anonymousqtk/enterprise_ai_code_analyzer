# OWASP Dependency-Check – chạy trực tiếp từ Java Analysis (Windows)

**Trạng thái: P15 adapter/worker đang kiểm thử, chưa nghiệm thu.**
Không phải scan code Java/SQL. Công cụ chỉ quét thành phần phụ thuộc có trong snapshot
(pom.xml, Gradle manifest/lock, JAR/WAR/EAR); không thực thi Maven/Gradle hoặc tải dependency.

## Khắc phục CVE-2026-6785 / CVE-2026-6786 – lỗi URL vượt 1000 ký tự

Phiên bản OWASP 12.1.6 (mặc định của script cũ) có giới hạn `reference.url`
1000 ký tự. Đây là bug [#8466](https://github.com/dependency-check/DependencyCheck/issues/8466),
được khắc phục ở bản **12.2.2** bằng migration H2 (#8467).
Script hiện ghim mặc định **12.2.2**. Không dùng 13.0.0 nếu chưa truyền NVD API key hợp lệ: 13.0.0 có regression [#8715](https://github.com/dependency-check/DependencyCheck/issues/8715), khiến CLI coi API key không được cấu hình là chuỗi rỗng và thất bại. PR #8716 là bản sửa upstream; image 13.0.0 hiện phát hành vẫn có regression. Script chặn 13.0.0 để tránh lặp lại lỗi.

**Không** xóa/sửa file H2 cũ theo cách thủ công, không cắt ngắn URL của CVE,
không bỏ qua CVE lỗi. Để tránh sử dụng cache đang cập nhật dở của 12.1.6,
đường dẫn mặc định mới là `C:\SecurityData\owasp-dependency-check-v12.2.2`.
Cache cũ được giữ nguyên để có thể xử lý/đối chiếu riêng nếu cần.

Trong PowerShell ở root repository, đóng các lượt cập nhật cũ, chạy:

```powershell
git switch feat/p10-java-analysis
git pull --ff-only origin feat/p10-java-analysis
.\scripts\dev\setup-p15-dependency-cache.ps1 `
  -UpdateDatabase -ApproveNetworkUpdate -ApproveImagePull
```

Nếu cập nhật không hoàn tất do NVD rate limit, kiểm tra log; cache mới vẫn chưa
được công nhận. Không khởi động worker cho tới khi updater thoát exit code 0.
Dừng backend cũ, khởi động lại từ **cùng PowerShell** sau khi thấy [READY].

## 1. Khởi tạo cơ sở dữ liệu NVD bằng script chính thức của dự án

Cơ sở dữ liệu `odc.mv.db` **không được tạo thủ công**. OWASP Dependency-Check
tạo cache H2 khi chạy CLI `--updateonly --data /data`.
Backend scan vẫn chạy offline và không cập nhật NVD trong yêu cầu quét.

Trên Windows, từ PowerShell tại root repository, sau khi khởi động Docker Desktop:

```powershell
.\scripts\dev\setup-p15-dependency-cache.ps1 `
  -UpdateDatabase -ApproveNetworkUpdate -ApproveImagePull
```

Script chỉ cập nhật khi operator cấp quyền truy cập mạng qua
`-ApproveNetworkUpdate`; không tự cập nhật ở backend hoặc âm thầm khi bấm Quét.
Bản cập nhật đầu tiên có thể mất thời gian và gặp giới hạn NVD nếu không có API key. Ở 12.2.2, API key được khuyến nghị nhưng không bắt buộc.
Không đóng Docker trong lúc updater đang chạy. Dùng phiên bản OWASP image thống nhất
cho cập nhật dữ liệu và quét (H2 schema có thể khác giữa các phiên bản).

Theo mặc định script đặt cache vào:
`C:\SecurityData\owasp-dependency-check-v13\odc.mv.db`.
Có thể thay đổi `-DataDir` bằng đường dẫn tuyệt đối của riêng bạn.

Nếu máy **đã có** cache hợp lệ và Docker image đã cài đặt, chỉ cần:

```powershell
.\scripts\dev\setup-p15-dependency-cache.ps1
```

Sau khi báo `[READY]`, script cấu hình ba biến môi trường
`P10_DEPENDENCY_CHECK_ENABLED`, `P10_DEPENDENCY_CHECK_IMAGE`,
`P10_DEPENDENCY_CHECK_DATA_DIR` cho phiên PowerShell hiện tại.

## 2. Khởi động backend trong đúng PowerShell

```powershell
.\scripts\dev\start-backend.ps1
```

Hãy dừng backend cũ trước để tránh instance chưa nhận cấu hình.
Không tự tạo file `odc.mv.db` rỗng để bỏ qua kiểm tra.

## 3. Cập nhật định kỳ và bảo vệ NVD cache

Để cập nhật cache sau này, dừng backend OWASP scans, chạy lại script
với `-UpdateDatabase -ApproveNetworkUpdate`, sau đó khởi động lại backend.

Script cập nhật không sử dụng API key. Nếu NVD giới hạn tốc độ hoặc môi trường
sử dụng NVD API key, sử dụng phương án updater được phê duyệt theo
tài liệu OWASP, tránh ghi token vào code/git/shell history và log.
Không chia sẻ một H2 database giữa updater và nhiều worker đồng thời;
phần worker hiện tại chỉ cho phép một lượt scan mỗi backend instance.

Tài liệu chính thức:
https://dependency-check.github.io/DependencyCheck/data/cacheh2.html
https://dependency-check.github.io/DependencyCheck/dependency-check-cli/arguments.html

## P10 Maven manifest-only: resolve offline không cần ZIP JAR

Nếu snapshot chỉ có `pom.xml` và các POM module, worker có thể resolve trực tiếp
trong container Maven riêng (không thực thi plugin trên máy host). **Mặc định tắt.**
Chỉ bật với dự án đã review và cache Maven do operator chủ động chuẩn bị.

Trong PowerShell tại root repo, Docker Desktop Linux containers đã chạy:

```powershell
.\scripts\dev\setup-p15-dependency-cache.ps1
.\scripts\dev\setup-p10-maven-offline-resolver.ps1 `
  -ProjectDir 'C:\\path\\to\\the-project-being-scanned' `
  -ApproveBuildExecution -ApproveNetworkAccess -ApproveImagePull
.\scripts\dev\start-backend.ps1
```

Nếu cache NVD chưa có, chạy `setup-p15-dependency-cache.ps1` cùng
`-UpdateDatabase -ApproveNetworkUpdate -ApproveImagePull` theo mục 1.

**Bắt buộc chọn đúng dự án mà snapshot được tạo từ đó.** Không dùng `-ProjectDir .\\backend` nếu đang quét source dự án khác: cache của backend không tự chứa thư viện của dự án đang quét. Script phải in `[READY]` sau khi xác minh offline bằng chính cache read-only; nếu thất bại, lỗi Maven chi tiết hiện trong PowerShell và chưa bật resolver.

Script chuẩn bị Maven riêng chỉ sử dụng mạng với sự chấp thuận của operator.
Khi nhấn **Chạy OWASP**, resolver mới chạy với Docker `--network=none`,
Docker image đã ghim digest, bind mount POM read-only, Maven cache read-only,
giới hạn CPU/RAM/PID/thời gian. Các JAR đã resolve được đặt trong thư mục
tạm riêng bên ngoài giới hạn ZIP upload 20 MB, sau đó worker OWASP quét offline.

**Giới hạn hiện tại:** cần `pom.xml` tại root của snapshot; cache phải chứa
đủ parent POM, Maven plugin và các dependency (kể cả transitive). Không tự
quét Gradle manifest-only; với Gradle hãy dùng Dependency-Check Gradle plugin
trong pipeline build tin cậy và nhập JSON. Không chứng nhận độ đầy đủ của
dependency tree chỉ dựa vào số JAR. Cache NVD riêng vẫn phải hợp lệ.
Không đổi sang P11 hoặc đánh dấu P10 hoàn tất nếu thiếu runtime evidence.

Lỗi mới có mã cụ thể: `MAVEN_RESOLVER_IMAGE_DIGEST_REQUIRED`,
`MAVEN_OFFLINE_CACHE_REQUIRED`, `MAVEN_ROOT_POM_REQUIRED`,
`MAVEN_OFFLINE_RESOLUTION_FAILED`, `MAVEN_RESOLVED_ZERO_ARTIFACTS`.
Trường hợp cache không đủ phải báo BLOCKED; tuyệt đối không biến thành
SUCCEEDED 0 findings.

## Vì sao chỉ có pom.xml / build.gradle mà kết quả lại BLOCKED?

OWASP Dependency-Check CLI không tự chạy Maven/Gradle để resolve dependency tree
chỉ từ file khai báo. Issue upstream #7639 mô tả trường hợp chỉ cung cấp pom.xml
thì CLI không tự phân giải dependency. Jar Analyzer cần JAR/WAR có metadata nhận diện;
Maven Central analyzer có thể bổ sung metadata nhưng cần truy cập mạng.
Tham khảo:
https://github.com/dependency-check/DependencyCheck/issues/7639
https://dependency-check.github.io/DependencyCheck/analyzers/index.html
https://dependency-check.github.io/DependencyCheck/data/index.html

Vì vậy P15 không được coi POM/Gradle manifest là một dependency artifact đã quét.
Nếu snapshot chỉ có manifest, UI trả `DEPENDENCY_MANIFESTS_ONLY` thay vì báo quét thành công.

### Maven – xuất các dependency JAR đã resolve

Tại máy phát triển tin cậy, trong thư mục chứa pom.xml, chạy:

```powershell
mvn -B -DincludeScope=runtime dependency:copy-dependencies `
  -DoutputDirectory=target/dependency
```

Đưa các file `target/dependency/*.jar` cùng source project vào ZIP mới,
upload ZIP thành snapshot mới, chờ P07 lập chỉ mục, sau đó chạy OWASP trên snapshot mới.
Lệnh Maven trên có thể tải dependency/plugin từ repository; chỉ chạy trên source đã
được kiểm tra và trong môi trường build của bạn. Platform worker **không** thực thi
Maven, Gradle, wrapper hoặc build script từ snapshot.

Với Gradle, cần export runtime classpath thành các JAR trong một thư mục (ví dụ
`build/dependency`) bằng task đã được review trong build logic của dự án; đưa thư mục
JAR đó vào ZIP snapshot. Không chỉ đưa `build.gradle` hoặc `gradle.lockfile`.

Nếu chỉ có JAR nhưng vẫn nhận `NO_COMPONENT_IDENTITIES`, các JAR đó có thể đã bị
shade/relocate hoặc không chứa Maven metadata. Cung cấp artifact nguyên gốc có
`META-INF/maven/**/pom.properties` / `pom.xml`, hoặc chạy Dependency-Check Maven/
Gradle plugin trong pipeline build đáng tin cậy rồi nhập báo cáo JSON.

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
