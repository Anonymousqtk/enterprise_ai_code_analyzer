# P02 — Đăng nhập thử trên Windows + VS Code (không cần đăng ký OIDC bên ngoài)

**Mục tiêu:** Bấm "Đăng nhập với OIDC" → Keycloak mở trang đăng nhập → đăng nhập người dùng thử → quay về ATLAS → thấy "Authenticated", tên và email → bấm "Đăng xuất phiên cục bộ" → trở lại "Not authenticated".

**Chỉ dành cho máy cá nhân để phát triển.** Keycloak dùng HTTP và database dev; không dùng cho production, không mở Internet.

## Cần cài một lần
1. [Docker Desktop](https://www.docker.com/products/docker-desktop/) trên Windows, mở ứng dụng và đợi Docker Engine chạy (biểu tượng Running).
2. Java JDK **21** và Maven (để lệnh `java -version` và `mvn -version` chạy được).
3. Node.js **22.12+**, npm; Python **3.12+**; VS Code và Git.
4. Mở terminal trong VS Code: **Terminal → New Terminal → PowerShell**.

Kiểm tra:
```powershell
docker --version
docker compose version
java -version
mvn -version
node -v
npm -v
python --version
```

## 1. Mở đúng branch
Clone lần đầu (nếu đã clone, bỏ qua clone):
```powershell
git clone https://github.com/Anonymousqtk/enterprise_ai_code_analyzer.git
cd enterprise_ai_code_analyzer
git fetch origin
git switch --track origin/feat/p02-identity-authentication
```
Nếu đã có branch local, dùng `git switch feat/p02-identity-authentication` rồi `git pull --ff-only`. Kiểm tra `git branch --show-current`.

## 2. Terminal 1 — Keycloak, chỉ chạy 1 lệnh
```powershell
./scripts/dev/start-keycloak.ps1
```
Lần đầu script tạo `.local/keycloak/settings.json`, `.local/keycloak/realm.json` và `.local/keycloak/admin.env` bằng mật khẩu ngẫu nhiên; sau đó chạy container `quay.io/keycloak/keycloak:26.4.4` qua Docker Compose. Đợi Keycloak khởi động. Kiểm tra trên browser:

- **http://127.0.0.1:8180/realms/atlas-dev/.well-known/openid-configuration** — phải thấy JSON có `issuer`.
- Trang quản trị **http://127.0.0.1:8180/admin/** (chỉ dùng khi cần).

**Xem tài khoản thử** (trong terminal VS Code riêng, KHÔNG gửi ảnh chứa mật khẩu):
```powershell
python scripts/dev/local_idp.py show
```
Script in username `atlas-tester` và password được tạo ngẫu nhiên. Lưu mật khẩu trong máy, không paste vào chat hoặc commit.

## 3. Terminal 2 — Spring Boot
```powershell
./scripts/dev/start-backend.ps1
```
Script tự đọc issuer, client ID, client secret, audience và callback từ `.local/keycloak/settings.json`, tự bật profile `oidc`. **Bạn không phải tự nhập 4 biến OIDC**.

Đợi terminal báo server chạy ở `127.0.0.1:8080`, mở **http://127.0.0.1:8080/actuator/health**, kỳ vọng `{"status":"UP"}`.

## 4. Terminal 3 — React frontend
```powershell
./scripts/dev/start-frontend.ps1
```
Mở **http://127.0.0.1:5173/#identity** trong Chrome/Edge. Không dùng `localhost` thay `127.0.0.1` vì cookie/OIDC callback đang cấu hình theo 127.0.0.1.

## 5. Đăng nhập bằng tài khoản thử
1. Trang ATLAS hiển thị **Not authenticated**.
2. Bấm **Đăng nhập với OIDC**.
3. Keycloak hiển thị trang đăng nhập. Điền **username và password mà lệnh `show` đã in**.
4. Bấm **Sign In**.
5. Trình duyệt quay về trang ATLAS `/#identity`, thấy **Authenticated**, display name `Atlas Tester`, email `atlas-tester@example.invalid`, `oidc-session`.
6. Bấm **Đăng xuất phiên cục bộ**. Trang hiển thị **Not authenticated**. Lưu ý: đây là logout khỏi ứng dụng, Keycloak SSO có thể còn hiệu lực; lần login sau có thể không hỏi lại password.

Kiểm tra cấu hình + API (terminal mới):
```powershell
python scripts/dev/verify-keycloak.py
```
Nếu chưa login bằng trình duyệt thì `GET /api/v1/identity/me` phải trả HTTP **401**; script kiểm tra điều đó từ một request Python độc lập, không dùng cookie phiên của trình duyệt.

## 6. Ý nghĩa 4 biến OIDC (script đã thiết lập hộ)
| Biến | Giá trị test tự động | Dùng để làm gì? |
|---|---|---|
| `OIDC_ISSUER_URI` | `http://127.0.0.1:8180/realms/atlas-dev` | Địa chỉ nhà cung cấp danh tính |
| `OIDC_CLIENT_ID` | `atlas-web` | ID ứng dụng được Keycloak nhận diện |
| `OIDC_CLIENT_SECRET` | Sinh ngẫu nhiên, giữ ở `.local/` | Mật khẩu riêng giữa backend và Keycloak |
| `OIDC_API_AUDIENCE` | `atlas-api` | JWT dành cho API nào |
| `OIDC_REDIRECT_URI` | `http://127.0.0.1:8080/login/oauth2/code/enterprise` | Callback Spring Security sau khi xác thực |

**Bạn không phải tạo realm/client/user bằng tay.** Chúng được import tự động từ JSON tạo trên máy.

## Xử lý lỗi thường gặp
- **`docker` not recognized**: Docker Desktop chưa cài hoặc chưa mở terminal mới sau khi cài.
- **Port 8180 in use**: tắt dịch vụ đang chiếm cổng hoặc sửa đồng bộ compose + issuer (không đổi riêng một nơi).
- **Trang Keycloak không mở**: `docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml logs -f keycloak`; đợi container sẵn sàng.
- **`Invalid redirect_uri`**: dùng chính xác `127.0.0.1`, không trộn với `localhost`; kiểm tra realm `atlas-dev` → Clients `atlas-web` → Valid redirect URIs.
- **`invalid_client` hoặc `401` sau callback**: kiểm tra `OIDC_CLIENT_SECRET` có khớp với client đã import; đừng xóa file local khi container đang còn realm cũ.
- **`issuer mismatch`**: truy cập URL well-known, xem trường `issuer` và so với script; không đổi hostname lung tung.
- **Frontend hiện Offline**: backend chưa chạy; mở `http://127.0.0.1:8080/actuator/health`.
- **Mở PowerShell script bị chặn**: sử dụng lệnh riêng trong phiên terminal `Set-ExecutionPolicy -Scope Process Bypass`, chỉ nếu hiểu rõ script được kiểm tra, hoặc chạy từng lệnh thủ công; không đổi chính sách toàn máy.
- **Muốn tạo lại từ đầu**: `docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml down`, sau đó xóa thư mục `.local/keycloak` **chỉ nếu chấp nhận mất toàn bộ tài khoản test đã tạo**, rồi chạy lại script. Không dùng `down -v` trên môi trường có dữ liệu cần giữ.

## Khi muốn dừng
Trong backend và frontend: **Ctrl+C**. Dừng Keycloak:
```powershell
docker compose --env-file .local/keycloak/admin.env -f compose.keycloak.yml down
```
Đóng VS Code không tự động xóa container/realm. Script `init` không ghi đè tài khoản đã tạo.

## Bảo mật và giới hạn
- `.local/` nằm trong `.gitignore`; mật khẩu test và realm chứa mật khẩu chỉ nằm trên máy.
- Docker container chỉ bind `127.0.0.1:8180`. **Không công khai** Keycloak dev qua mạng.
- Test này chứng minh luồng browser login ở máy bạn; CI có thể test discovery và fail-closed API. Không chứng minh production SSO, authorization, session rotation ở cụm, RBAC/tenant hoặc bảo mật triển khai.
- P03 vẫn là bước sau và chưa được triển khai.

### Lưu ý về quyền file

File import `.local/keycloak/realm.json` được đặt quyền có thể đọc từ container vì Keycloak chạy bằng tài khoản không phải root. File này **có client secret và mật khẩu test**, nên chỉ dùng trên máy cá nhân đáng tin cậy, thư mục `.local/` tuyệt đối không được commit hoặc chia sẻ. Các file `settings.json` và `admin.env` vẫn giới hạn quyền riêng tư; không dùng cấu hình test trên máy chung nhiều người.
