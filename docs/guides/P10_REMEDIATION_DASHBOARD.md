# P10 Remediation-first Dashboard — hướng dẫn nghiệm thu UI

**Phạm vi:** toàn bộ trang `/#java-analysis`, không chỉ các ô Checkstyle/Semgrep.
**Trạng thái:** UI triển khai trên `feat/p10-java-analysis`; P10 chưa nghiệm thu, P11 khóa.

## Tiêu chí thiết kế

- Trên cùng: chỉ hiển thị các số liệu thực tế gồm Java AST files scanned, số file
  có findings, số findings, và số file Java chưa quét.
- Không render danh sách file `SCANNED` lành mạnh. Coverage chỉ có tổng số và
  các file `SKIPPED_*`/rule `UNSUPPORTED`/không chạy.
- Phần chính **File có vấn đề và cách khắc phục** chỉ gom những file có finding
  từ AST/PMD/Checkstyle/Semgrep, theo đúng snapshot và lượt mới nhất của mỗi engine.
- Mặc định ưu tiên logic, bảo mật, tài nguyên/maintainability; cảnh báo
  Checkstyle và import thừa không được trộn vào hàng đầu. Bộ lọc có chế độ
  “Tất cả” và “Chỉ quy ước / định dạng”.
- Mỗi finding có: mức độ ưu tiên, rule/engine, file/dòng, giải thích,
  các bước xử lý và test kiểm chứng. Bấm “Xem cách sửa và mã nguồn” mới tải
  đoạn thực tế quanh dòng từ đúng snapshot qua API có phân quyền.
- Những rule có mẫu remediation (SQL concat, secrets, resources, complexity,
  imports, Semgrep CE security) cung cấp đoạn code before/after **minh họa**;
  không tạo unified diff giả mạo. Với import đơn giản có đề xuất loại bỏ
  dòng import thực tế, phải kiểm tra type resolution trước khi áp dụng.
- Có nút copy **yêu cầu sửa code cho AI Agent** chứa code context đã giới hạn
  và redaction để agent có thể đề xuất bản vá, nhưng không chạy AI tự động.
  Không ghi đè source. Người dùng kiểm tra prompt trước khi sử dụng.
- Cấu hình, engine catalog, lịch sử, ngôn ngữ và nhật ký kỹ thuật được
  giữ trong `<details>` đóng mặc định khi đã có kết quả; khi không có
  lượt AST thì hộp chọn nguồn vẫn mở để người dùng bắt đầu.
- Dữ liệu thiếu/timeout/cross-snapshot phải báo lỗi/giới hạn, không hiện PASS giả.

## Bảo mật / provenance

- Backend source context `GET /java-analysis/remediation/source-context` nhận
  engine, runId, findingId; kiểm tra `project:read` và đối chiếu finding với
  đúng tenant/run/snapshot trước khi mở file.
- Mỗi response chỉ 9 dòng, mỗi dòng tối đa 320 ký tự; giá trị gợi ý secret
  được redacted. Không trả toàn bộ file và không tự sinh patch.
- Code before/after catalog là **reference examples**, không phải
  dạng mã đã được xác minh đúng với source người dùng. Cần compile/test
  và xem xét hành vi nghiệp vụ sau sửa.
- Số file đã quét báo trong Summary/Coverage là chỉ số AST đã được lập manifest,
  **không phải** tổng file được xác nhận bởi tất cả engine.
  PMD/Checkstyle/Semgrep hiện chưa cung cấp complete file-level attestation
  nên không tự cộng các số đếm đó thành 'tổng đã quét sâu'.

## Các bước xác nhận trên Windows

1. Cập nhật nhánh `feat/p10-java-analysis`, khởi động frontend/backend.
2. Mở `http://127.0.0.1:5173/#java-analysis`, chọn Java ZIP đã index.
3. Chạy Java AST và ít nhất một engine khác (PMD/Semgrep) trong “Công cụ”.
4. Xem phần đầu: tổng số file Java quét, số file có vấn đề, findings, chưa quét.
5. Kiểm tra danh sách **chỉ chứa file có findings**; không xuất danh sách
   đầy đủ của file đã quét thành công.
6. Mở một finding SQL / resource / secret / unused import:
   - Kiểm tra mã nguồn thật, vị trí dòng, redaction.
   - Xem nguyên nhân, hướng khắc phục, code trước/sau nếu có mẫu an toàn.
   - Copy yêu cầu cho AI Agent, kiểm tra nội dung trước khi sử dụng.
7. Chuyển bộ lọc giữa “Ưu tiên lỗi logic và bảo mật” / “Tất cả cảnh báo”.
8. Mở phần Coverage, xác nhận file bị skip/rule unsupported còn được công khai.
9. Mở các mục kỹ thuật nếu cần quản lý và kiểm toán, đảm bảo chức năng cũ hoạt động.
10. Kiểm tra CI và ký nghiệm thu UI; **không ký nghiệm thu P10.5** nếu thiếu
    cross-file taint, file attestation, SpotBugs/FSB, QA regression và người dùng
    chưa phê duyệt toàn bộ.

Bài kiểm thử:
`frontend/tests/java-analysis.test.mjs`,
`JavaAnalysisIntegrationTest`,
`scripts/quality/p10_browser_smoke.py`.

## P10 focused workspace update (2026-12-04)

The Java Analysis page now has four **mutually exclusive** sections under a compact
summary strip: **Vấn đề cần xử lý**, **Công cụ phân tích**, **Độ bao phủ**,
**Lịch sử**. No more multiple full-height sections rendered in one long document.

### Tool activation: click status → show exactly that tool

- Open the **Công cụ phân tích** tab.
- Left column is the live engine status list. Click the entire PMD,
  Checkstyle, Semgrep or AST row to activate **one** working panel on the right.
- **Only the chosen engine component is mounted.** No other engine runs or history
  is shown until explicitly selected.
- AST selected: shows the real organization/project/snapshot/policy controls
  and the existing P10 AST run button.
- PMD selected: shows current worker readiness and the PMD run button.
  Historical findings are inside a closed disclosure, not a giant list.
- Checkstyle/Semgrep selected: one run button, readiness diagnostics,
  history/findings behind a disclosure.
- Unavailable tools can still be selected to see their specific prerequisites,
  but have **no executable button** or false SUCCESS claim.
- After a scan or manual refresh, live readiness is reloaded.
- The **Xem các vấn đề đã phát hiện** shortcut returns to actionable findings.

### Professional navigation and accessibility

- Desktop: compact status rail + one right-side workspace.
- Mobile: engine choices form responsive tiles above the selected workspace.
- The top tab row is keyboard accessible using Left/Right, Home, End.
- Selected tools use a visual accent and `aria-pressed`; tabs expose
  `aria-selected`, labelled tabpanels and focus states.
- Subtle hover/entrance transitions use CSS only; animations switch off with
  `prefers-reduced-motion:reduce`.
- New engine selections do not destroy historical results; component state
  reloads from the authorized APIs when revisited.
- Issue-first view, exceptions-only coverage, safe code before/after review and
  source-level remediation from earlier P10 remain unchanged.

### Verify locally

```powershell
git switch feat/p10-java-analysis
git pull --ff-only origin feat/p10-java-analysis
npm run --prefix frontend test
npm run --prefix frontend check
```

Open `http://127.0.0.1:5173/#java-analysis` and validate:
1. Switching top tabs replaces the content rather than stacking panels.
2. Clicking PMD opens only PMD, Checkstyle only Checkstyle, Semgrep only Semgrep.
3. Clicking an unimplemented tool shows its prerequisites, without Run.
4. Switching back to a tool reloads history; switching tabs retains current
   project and snapshot selection.
5. File success counts remain aggregate; only findings/skips are listed.
6. On mobile no horizontal overflow; keyboard focus and reduced-motion remain usable.

P10 is **not accepted** by this UI change. Keep P11 blocked.


## Tiến độ chạy theo từng engine (2026-12-04)

- Áp dụng cho JavaParser AST, PMD, Checkstyle và Semgrep.
- Bấm **Chạy**: hiện progress bar dạng **indeterminate** (vạch sáng chuyển động),
  thời gian thực tế đã trôi qua và tên engine đang chạy. Nút của engine đó
  bị khóa để tránh chạy trùng.
- Nếu chọn công cụ hoặc tab khác khi request vẫn chờ, trạng thái tiến độ
  được giữ ở cấp trang P10; một thanh gọn cho phép **Mở công cụ** đang chạy.
- Khi HTTP request trả về kết quả thực, hiển thị:
  **Đã hoàn thành** khi thành công;
  **Đã kết thúc · Phạm vi chưa đầy đủ** với Java AST `PARTIAL`;
  **Phân tích không thành công** khi engine FAILED/TIMED_OUT hoặc API lỗi.
  Luôn giữ số giây/phút đã chạy và lý do từ kết quả nếu có.
- Không giả lập 10%, 70%, 90% bằng timer hoặc thời gian trung bình.
  Endpoint `POST /runs` hiện xử lý **đồng bộ**; chưa có sự kiện
  `processedFiles/totalFiles` theo thời gian thực. Thanh hiển thị
  **không có % trong lúc chạy**, và chỉ hiển thị trạng thái kết thúc khi
  API thực sự phản hồi.
- Browser refresh/navigate rời toàn bộ ứng dụng có thể làm mất
  thông tin về request đang chạy: để hỗ trợ chạy bền vững và % chính xác
  phải bổ sung backend async job + status endpoint, persistence và polling/SSE
  ở P10 trước khi nghiệm thu enterprise.
- Accessibility: `role=progressbar`, thanh không xác định bỏ `aria-valuenow`;
  sau thành công mới có `aria-valuenow=100`; elapsed timer không
  khiến screen reader đọc lại mỗi giây; hỗ trợ reduced-motion.

### Kiểm tra nhanh

1. Chọn snapshot Java hợp lệ, mở tab **Công cụ phân tích**, chọn PMD.
2. Bấm chạy, thấy PMD **Đang phân tích mã nguồn**, thanh chuyển động và
   **Đã chạy X giây**; nút PMD tạm khóa.
3. Chuyển sang tab **Vấn đề cần xử lý**, thấy thanh PMD thu gọn cùng
   nút **Mở công cụ**; quay lại PMD không phát sinh job thứ hai.
4. Sau khi request trả kết quả, xem trạng thái Đã hoàn thành/Thất bại;
   lỗi không bị coi là 100% đã quét.
5. Thực hiện tương tự cho Checkstyle, Semgrep, JavaParser AST; với
   AST kiểm tra trường hợp `PARTIAL`.
6. Xác minh với snapshot nhiều file và engine trả lỗi; không hiện
   phần trăm ước đoán như tiến độ thực.
