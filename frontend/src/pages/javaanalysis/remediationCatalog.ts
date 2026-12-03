/** Reviewed examples only. Never claim these snippets are an exact patch for uploaded code. */
export type Remediation={
  title:string;cause:string;steps:string[];before?:string;after?:string;
  check:string;confidence:'example'|'review';autoFixable:boolean
}
const recipes:Record<string,Remediation>={
  JAVA_UNUSED_IMPORT:{
    title:'Bỏ import không dùng sau khi kiểm tra tham chiếu',
    cause:'Import được khai báo nhưng không có tham chiếu AST rõ ràng. Phân giải symbol chưa hoàn chỉnh có thể tạo cảnh báo sai.',
    steps:['Kiểm tra class hoặc annotation có thực sự dùng import này không.',
      'Xóa riêng dòng import không sử dụng; tránh xóa import static hoặc import có tham chiếu gián tiếp.',
      'Biên dịch và chạy kiểm thử để xác nhận.'],
    before:'import java.util.List;\n\nclass Example { }',
    after:'class Example { }',
    check:'Biên dịch Java và chạy formatter/import optimizer.',confidence:'example',autoFixable:false},
  JAVA_SQL_CONCAT:{
    title:'Thay SQL ghép chuỗi bằng tham số',
    cause:'Câu truy vấn ghép một biểu thức động; nếu dữ liệu không đáng tin cậy có thể dẫn đến SQL Injection.',
    steps:['Xác định đầu vào động và nơi xuất phát dữ liệu (controller, service, request).',
      'Dùng PreparedStatement hoặc tham số bind của JPA/JdbcTemplate.',
      'Kiểm tra cả nhánh lỗi, quyền DB và bộ kiểm thử với dữ liệu có ký tự đặc biệt.'],
    before:'String sql = "SELECT * FROM users WHERE id=" + userId;\nstatement.executeQuery(sql);',
    after:'String sql = "SELECT * FROM users WHERE id = ?";\ntry (PreparedStatement ps = connection.prepareStatement(sql)) {\n    ps.setLong(1, userId);\n    try (ResultSet rs = ps.executeQuery()) {\n        // Đọc kết quả an toàn tại đây\n    }\n}',
    check:'Test với dấu nháy và dữ liệu đầu vào xấu; chỉ chấp nhận bind parameter thay vì escaping thủ công.',confidence:'example',autoFixable:false},
  JAVA_HARDCODED_SECRET:{
    title:'Chuyển thông tin nhạy cảm ra ngoài mã nguồn',
    cause:'Một biến có tên gợi ý credential được gán literal. Giá trị bí mật đã được ẩn trong findings.',
    steps:['Không log hoặc đưa secret vào bản vá; xác minh đó có phải credential thật không.',
      'Nếu đã commit credential thật, thu hồi/rotate credential ngay và rà soát lịch sử repository.',
      'Dùng Secret Manager hoặc biến môi trường do hệ thống cấp; xác minh quyền và giá trị mặc định.'],
    before:'private final String password = "my-real-secret";',
    after:'String password = System.getenv("DB_PASSWORD");\nif (password == null || password.isBlank()) {\n    throw new IllegalStateException("Missing DB_PASSWORD");\n}',
    check:'Kiểm tra secret scan trong lịch sử, secret rotation và cơ chế cấp secret ở production.',confidence:'example',autoFixable:false},
  JAVA_COMPLEX_METHOD:{
    title:'Tách phương thức và làm rõ trách nhiệm',
    cause:'Số nhánh điều kiện cao khiến kiểm thử, bảo trì và kiểm soát logic khó hơn.',
    steps:['Xác định trách nhiệm chính và các nhánh lặp lại.',
      'Tách validation, xử lý nghiệp vụ và mapping thành các phương thức có tên rõ.',
      'Giữ nguyên hành vi ngoại lệ và giao dịch; bổ sung kiểm thử cho từng nhánh.'],
    before:'void process(Order o) {\n    if (o == null) { throw new IllegalArgumentException(); }\n    if (o.isValid()) { /* validate + map + save + notify */ }\n}',
    after:'void process(Order order) {\n    validate(order);\n    saveOrder(mapOrder(order));\n    notifyIfRequired(order);\n}',
    check:'Kiểm thử hồi quy và so sánh cyclomatic complexity trước/sau.',confidence:'example',autoFixable:false},
  JAVA_RESOURCE_LEAK:{
    title:'Đảm bảo tài nguyên được đóng trong mọi nhánh',
    cause:'Có đối tượng dạng tài nguyên được tạo nhưng chưa tìm thấy close()/try-with-resources đáng tin cậy.',
    steps:['Xác nhận tài nguyên có được trả về cho caller hay được framework quản lý không.',
      'Nếu do phương thức hiện tại sở hữu, dùng try-with-resources.',
      'Kiểm thử đường lỗi/exception và áp lực connection/file descriptor.'],
    before:'InputStream in = new FileInputStream(path);\nint firstByte = in.read();',
    after:'try (InputStream in = new FileInputStream(path)) {\n    int firstByte = in.read();\n}',
    check:'Kiểm tra đường đóng tài nguyên khi throw exception; không đóng resource do framework sở hữu.',confidence:'example',autoFixable:false},
  'p10.java.dynamic-jdbc-query':{
    title:'Dùng SQL tham số thay cho biểu thức nối chuỗi',
    cause:'Semgrep nhận diện mẫu thực thi JDBC với chuỗi động; chưa có bằng chứng luồng dữ liệu toàn chương trình.',
    steps:['Tìm nơi giá trị động được tạo và xác định tính tin cậy.','Chuyển JDBC sang PreparedStatement với placeholder.','Viết test injection.'],
    before:'statement.executeQuery("SELECT * FROM users WHERE name = \'" + name + "\'");',
    after:'try (PreparedStatement ps = connection.prepareStatement(\n        "SELECT * FROM users WHERE name = ?")) {\n    ps.setString(1, name);\n    try (ResultSet rs = ps.executeQuery()) { /* đọc kết quả */ }\n}',
    check:'Kiểm tra kiểu dữ liệu khi bind và kiểm thử SQL injection.',confidence:'example',autoFixable:false},
  'p10.java.runtime-command-exec':{
    title:'Hạn chế thực thi lệnh hệ điều hành',
    cause:'Runtime.exec nhận biểu thức có thể phụ thuộc đầu vào; static rule không chứng minh exploit.',
    steps:['Ưu tiên Java API thay vì gọi shell.','Nếu không thể tránh, dùng danh sách lệnh/đối số cố định và allowlist.','Chạy với tài khoản ít quyền trong sandbox.'],
    before:'Runtime.getRuntime().exec(commandFromRequest);',
    after:'new ProcessBuilder("/usr/bin/convert", "--", verifiedInputPath)\n    .redirectErrorStream(true).start();\n// Chỉ dùng khi verifiedInputPath đã được xác minh/allowlist.',
    check:'Không nối shell command từ request, kiểm tra quyền OS và timeout process.',confidence:'example',autoFixable:false},
  'p10.java.weak-ecb-mode':{
    title:'Thay ECB bằng AEAD có nonce duy nhất',
    cause:'ECB bộc lộ cấu trúc lặp của plaintext; không cung cấp xác thực dữ liệu.',
    steps:['Chọn AES-GCM cho bản mã mới; thiết kế lưu nonce + tag.','Không sử dụng lại nonce với cùng khóa.','Lập kế hoạch tương thích và di trú dữ liệu đã mã hóa.'],
    before:'Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");',
    after:'Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");\nbyte[] nonce = new byte[12];\nSecureRandom.getInstanceStrong().nextBytes(nonce);\ncipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));',
    check:'Xác minh nonce duy nhất, quản lý key, dữ liệu AAD và test xác thực tag.',confidence:'example',autoFixable:false}
}
export function remediationFor(ruleCode:string,engine:string):Remediation{
  const known=recipes[ruleCode];if(known)return known
  const rule=ruleCode.toLowerCase()
  if(rule.includes('unusedimport')||rule.includes('unnecessaryimport'))return recipes.JAVA_UNUSED_IMPORT
  if(rule.includes('close')||rule.includes('resourceleak'))return recipes.JAVA_RESOURCE_LEAK
  if(rule.includes('complex')||rule.includes('deeplynested')||rule.includes('excessivemethod'))return recipes.JAVA_COMPLEX_METHOD
  if(rule.includes('sql')||rule.includes('jdbc'))return recipes.JAVA_SQL_CONCAT
  if(rule.includes('password')||rule.includes('secret'))return recipes.JAVA_HARDCODED_SECRET
  if(rule.includes('emptycatch')||rule.includes('avoidcatchingthrowable'))return {
    title:'Xử lý ngoại lệ có ngữ cảnh rõ ràng',
    cause:'Bắt ngoại lệ quá rộng hoặc bỏ qua lỗi có thể che giấu nguyên nhân thực tế.',
    steps:['Chỉ bắt exception mà phương thức có khả năng phục hồi.','Log ngữ cảnh an toàn hoặc chuyển exception phù hợp.','Không in secret hoặc dữ liệu cá nhân khi log.'],
    before:'try { perform(); } catch (Throwable ignored) { }',
    after:'try { perform(); }\ncatch (IOException exception) {\n    throw new UncheckedIOException("Operation failed", exception);\n}',
    check:'Kiểm thử đường lỗi; điều chỉnh loại exception và hợp đồng API thực tế.',confidence:'example',autoFixable:false}
  if(engine==='Checkstyle')return {
    title:'Điều chỉnh theo coding convention',
    cause:'Rule Checkstyle phát hiện vi phạm quy ước mã nguồn, không nhất thiết là lỗi logic.',
    steps:['Mở vị trí file/dòng, đọc chính xác rule gốc.','Đối chiếu cấu hình Checkstyle dự án; chỉ thay đổi cú pháp/định dạng cần thiết.',
      'Chạy lại Checkstyle và compile/test để tránh thay đổi hành vi.'],
    check:'Xác nhận rule biến mất mà không làm thay đổi hành vi.',confidence:'review',autoFixable:false}
  return {
    title:'Xác minh nguyên nhân và sửa tại vị trí nguồn',
    cause:'Engine báo tín hiệu nhưng chưa có đủ ngữ cảnh hoặc recipe đã được kiểm chứng để tạo bản vá cụ thể.',
    steps:['Mở đoạn nguồn quanh dòng báo lỗi và đối chiếu các chỗ sử dụng liên quan.',
      'Xác minh bằng test hoặc phân tích bổ sung trước khi thay đổi.',
      'Viết bản sửa nhỏ, chạy build/test và quét lại với cùng rule.'],
    check:'Không áp dụng bản vá tự động khi chưa có bằng chứng xác thực.',confidence:'review',autoFixable:false}
}
