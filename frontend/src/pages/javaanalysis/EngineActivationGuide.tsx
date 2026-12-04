import type { EngineCapability } from '../../features/javaanalysis/api/javaAnalysis'

const instructions:Record<string,{purpose:string;requirement:string;step:string}>={
  'java-ast':{
    purpose:'Phân tích cú pháp và 5 tín hiệu Java.',
    requirement:'Snapshot có file Java và policy P09.',
    step:'Chạy tại phần Thiết lập và xem Coverage từng file/rule.'},
  'pmd-java':{
    purpose:'Lỗi lập trình, thiết kế, hiệu năng và các quy tắc Java source-only.',
    requirement:'Docker Desktop, image PMD theo digest SHA-256, backend bật worker.',
    step:'Sử dụng lệnh check-p10-pmd.ps1 và khu vực PMD phía dưới.'},
  checkstyle:{
    purpose:'Định dạng, convention, tên lớp/hàm, import và cấu trúc mã Java.',
    requirement:'Docker JRE image pinned digest, Checkstyle all-in-one JAR được phê duyệt và SHA-256.',
    step:'Chạy setup-p10-source-engines.ps1 -EnableCheckstyle -CheckstyleJar <đường dẫn JAR>.'},
  semgrep:{
    purpose:'Tín hiệu bảo mật theo bộ 3 quy tắc Java cục bộ; không có Pro interfile.',
    requirement:'Docker Semgrep CE image pinned digest và P10_SEMGREP_ENABLED.',
    step:'Chạy setup-p10-source-engines.ps1 -EnableSemgrep, rồi khởi động lại backend.'},
  spotbugs:{
    purpose:'Phân tích lỗi và độ tin cậy ở mức bytecode.',
    requirement:'Bytecode .class/JAR cùng classpath; worker build cách ly có sự cho phép.',
    step:'Cần triển khai P10.2-C; hiện chưa có nút chạy trong platform.'},
  'find-security-bugs':{
    purpose:'Các mẫu lỗi bảo mật của SpotBugs plugin.',
    requirement:'SpotBugs đã có bytecode và plugin Find Security Bugs được kiểm tra phiên bản.',
    step:'Phụ thuộc P10.2-C; chưa được triển khai trong platform.'},
  codeql:{
    purpose:'Taint/data-flow liên phương thức và phân tích truy vết nguồn → đích.',
    requirement:'CodeQL CLI/query packs, Java database, điều kiện giấy phép phù hợp.',
    step:'Kiểm tra quyền sử dụng CodeQL trước khi xây worker P10.2-D.'},
  'semgrep-pro':{
    purpose:'Phân tích chuyên sâu liên file bằng engine thương mại.',
    requirement:'Tài khoản/giấy phép Semgrep Pro phù hợp.',
    step:'Không đồng nhất Semgrep CE đang có với chức năng Pro.'},
  sonarqube:{
    purpose:'Quality Gate và danh mục issues trên SonarQube Server.',
    requirement:'Máy chủ, URL, token có quyền, project key và bản phân tích Java.',
    step:'Đã có adapter đồng bộ issues từ server. Cấu hình P10_SONAR_URL, TOKEN, PROJECT_KEY và SNAPSHOT_SHA256 ở backend; không chạy scanner trong nền.'},
  openrewrite:{
    purpose:'Đề xuất refactor hoặc tạo bản vá có thể kiểm duyệt.',
    requirement:'Recipe, build/context đáng tin cậy, test và người duyệt patch.',
    step:'P10.2-F chưa triển khai; không tự sửa source chưa được phê duyệt.'},
  'dependency-check':{
    purpose:'Quét CVE trên dependency artifacts của snapshot bằng Docker offline hoặc nhập báo cáo JSON.',
    requirement:'Docker image được ghim digest, NVD cache đã chuẩn bị, snapshot có pom.xml hoặc JAR/WAR/Gradle.',
    step:'Bật P10_DEPENDENCY_CHECK_ENABLED, IMAGE và DATA_DIR ở backend. Engine quét offline; P15 chưa nghiệm thu.'},
  cyclonedx:{
    purpose:'Xuất SBOM và chuỗi cung ứng phần mềm.',
    requirement:'Dependency graph/build manifests và phiên bản CycloneDX.',
    step:'Thuộc P15, chưa được tích hợp.'}
}
export function EngineActivationGuide({engine}:{engine:EngineCapability}){
  const guide=instructions[engine.id]
  if(!guide)return null
  return <details className="p10-advanced">
    <summary>Engine này dùng để làm gì và cần gì để chạy?</summary>
    <p><strong>Chức năng:</strong> {guide.purpose}</p>
    <p><strong>Điều kiện:</strong> {guide.requirement}</p>
    <p><strong>Thực hiện:</strong> {guide.step}</p>
    {(engine.id==='checkstyle'||engine.id==='semgrep'||engine.id==='sonarqube'||engine.id==='dependency-check')&&
      <a className="p10-action-link" href={engine.id==='dependency-check'
          ?'https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/blob/feat/p10-java-analysis/docs/guides/P15_DEPENDENCY_CHECK_WORKER_WINDOWS.md'
          :engine.id==='sonarqube'
          ?'https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/blob/feat/p10-java-analysis/docs/guides/P10_SONAR_OWASP_INTEGRATION.md'
          :'https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/blob/feat/p10-java-analysis/docs/guides/P10_ALL_ENGINES_WINDOWS.md'}
        target="_blank" rel="noopener noreferrer">Hướng dẫn thiết lập trên Windows</a>}
  </details>
}
