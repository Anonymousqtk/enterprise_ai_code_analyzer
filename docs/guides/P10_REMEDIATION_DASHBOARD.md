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
