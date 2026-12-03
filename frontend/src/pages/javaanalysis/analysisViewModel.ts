import type { JavaCoverage, JavaFinding, JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
export type Action = {id:string;level:'high'|'medium'|'info';title:string;detail:string;href?:string;linkText?:string}
export type ProjectContext={
  hasProject:boolean; hasSnapshot:boolean; indexed:boolean; javaFilesIndexed?:number; enabledRulesConfigured?:number; hasPolicy:boolean;
  indexLoading:boolean; evidenceLoading:boolean; run?:JavaRun; coverage?:JavaCoverage|null;
  findings:JavaFinding[]
}
export const ruleDisplayName:Record<string,string>={
  JAVA_UNUSED_IMPORT:'Import có thể không sử dụng',
  JAVA_SQL_CONCAT:'Ghép chuỗi truy vấn SQL',
  JAVA_HARDCODED_SECRET:'Thông tin bí mật có thể nằm trong mã',
  JAVA_COMPLEX_METHOD:'Phương thức Java phức tạp',
  JAVA_RESOURCE_LEAK:'Tài nguyên có thể chưa được đóng'
}
export const fileStatusLabel:Record<string,string>={
  SCANNED:'Đã quét',SKIPPED_TOO_LARGE:'File quá lớn',SKIPPED_BINARY:'File nhị phân',
  SKIPPED_FINDING_LIMIT:'Vượt giới hạn tín hiệu',SKIPPED_SCANNER_LIMIT:'Vượt giới hạn bộ quét',
  SKIPPED_ENCODING:'Lỗi mã hóa UTF-8',SKIPPED_PARSE_ERROR:'Không phân tích được cú pháp Java'
}
export const ruleStatusLabel:Record<string,string>={
  EXECUTED:'Đã chạy heuristic',UNSUPPORTED:'Chưa hỗ trợ',DISABLED:'Đã tắt',
  NOT_RUN_NO_FILES:'Chưa chạy vì không có file phù hợp'
}
export function verificationLabel(value?:string):string{
  if(value==='VERIFIED_LIMITED')return 'Đã xác minh trong phạm vi giới hạn'
  if(value==='INCOMPLETE')return 'Chưa phân tích đủ'
  if(value==='UNVERIFIED')return 'Chưa có bằng chứng xác minh'
  return 'Chưa có kết quả'
}
export function projectActions(ctx:ProjectContext):Action[]{
  if(!ctx.hasProject)return [{id:'project',level:'high',title:'Chọn dự án cần đánh giá',
    detail:'Chọn tổ chức và dự án để xem dữ liệu thực tế, không cần nhập mã kỹ thuật.'}]
  if(!ctx.hasSnapshot)return [{id:'source',level:'high',title:'Thêm mã nguồn vào dự án',
    detail:'Tải ZIP hoặc file Java tại Code Analysis để hệ thống tạo snapshot cách ly.',
    href:'#analysis',linkText:'Mở phần tải mã nguồn'}]
  if(ctx.indexLoading)return [{id:'indexwait',level:'info',title:'Đang kiểm tra chỉ mục mã nguồn',
    detail:'Hệ thống xác nhận snapshot đã được lập chỉ mục ở P07 trước khi chạy.'}]
  if(!ctx.indexed)return [{id:'index',level:'high',title:'Lập chỉ mục cho snapshot',
    detail:'Mở Source Explorer, chọn cùng snapshot và nhấn Lập chỉ mục. Chưa thể chạy P10 trước bước này.',
    href:'#explorer',linkText:'Đi đến Source Explorer'}]
  if(ctx.javaFilesIndexed===0)return [{id:'no-java-index',level:'high',
    title:'Snapshot đã lập chỉ mục nhưng không có file Java',
    detail:'P10 chỉ đọc file Java. Hãy kiểm tra file ZIP và ngôn ngữ được nhận diện trong Source Explorer.',
    href:'#explorer',linkText:'Kiểm tra cấu trúc mã nguồn'}]
  if(!ctx.hasPolicy)return [{id:'policy',level:'high',title:'Tạo chính sách phân tích',
    detail:'Thiết lập profile và phiên bản rule tại Rule & Policy Center (P09).',
    href:'#policies',linkText:'Mở quản lý chính sách'}]
  if(ctx.enabledRulesConfigured===0)return [{id:'no-enabled',level:'high',
    title:'Policy chưa bật quy tắc nào',
    detail:'Cần bật ít nhất một heuristic phù hợp và lưu revision mới trong P09 trước khi chạy.',
    href:'#policies',linkText:'Mở Policy Center'}]
  if(!ctx.run)return [{id:'run',level:'high',title:'Chạy phân tích Java lần đầu',
    detail:'Chọn snapshot và policy, sau đó nhấn Chạy phân tích để tạo bằng chứng thực tế.',
    href:'#p10-setup',linkText:'Đến khu vực chạy phân tích'}]
  if(ctx.evidenceLoading)return [{id:'wait',level:'info',title:'Đang đối soát bằng chứng phân tích',
    detail:'Đang tải danh sách file Java, trạng thái các rule và kết quả của lượt chạy đã chọn.'}]
  const c=ctx.coverage
  if(!c)return [{id:'evidence',level:'high',title:'Không tải được báo cáo xác minh',
    detail:'Kiểm tra kết nối hoặc chọn một lượt chạy khác. Không được coi 0 findings là kết quả an toàn.'}]
  const actions:Action[]=[]
  if(c.verification==='UNVERIFIED')actions.push({id:'unverified',level:'high',
    title:'Chạy lại để lấy bằng chứng xác minh',
    detail:'Lượt phân tích cũ hoặc dữ liệu kiểm toán không khớp. Cần chạy P10 phiên bản mới.',
    href:'#p10-setup',linkText:'Chạy lại phân tích'})
  if(c.expectedJavaFiles===0)actions.push({id:'java',level:'high',title:'Snapshot chưa có file Java',
    detail:'Kiểm tra nội dung ZIP và chỉ mục P07. Không thể xác minh Java khi không có file Java.',
    href:'#explorer',linkText:'Kiểm tra chỉ mục'})
  if(c.skippedFiles>0)actions.push({id:'skipped',level:'high',
    title:'Xử lý '+c.skippedFiles+' file Java chưa được quét',
    detail:'Xem bảng Chi tiết file để biết tên file và nguyên nhân như dung lượng, mã hóa hoặc giới hạn máy quét.',
    href:'#p10-evidence',linkText:'Xem các file cần xử lý'})
  if(c.unsupportedRules>0)actions.push({id:'unsupported',level:'medium',
    title:c.unsupportedRules+' quy tắc đang bật chưa có bộ phân tích',
    detail:'Đây là giới hạn thực sự của P10. Nếu chỉ kiểm thử phạm vi heuristic, tạo revision riêng với rule được hỗ trợ; không xem đó là hoàn tất kiểm tra bảo mật.',
    href:'#policies',linkText:'Xem chính sách P09'})
  if(c.enabledRules===0)actions.push({id:'disabled',level:'high',
    title:'Không có quy tắc nào được bật',
    detail:'Cần bật các quy tắc phù hợp và tạo revision mới trước khi phân tích.',
    href:'#policies',linkText:'Cấu hình lại rule'})
  if(ctx.findings.length>0)actions.push({id:'findings',level:'medium',
    title:'Rà soát '+ctx.findings.length+' tín hiệu cần xác minh',
    detail:'Mở chi tiết từng vị trí mã, đánh giá ngữ cảnh trước khi sửa. Đây là dấu hiệu heuristic, chưa phải lỗi đã xác nhận.',
    href:'#p10-findings',linkText:'Xem findings'})
  if(c.nonJavaFiles>0)actions.push({id:'other',level:'info',
    title:c.nonJavaFiles+' file ngoài Java chưa thuộc phạm vi P10',
    detail:'Các ngôn ngữ khác cần analyzer riêng ở các giai đoạn sau; chưa thể kết luận toàn bộ dự án đã được phân tích.'})
  if(c.verification==='VERIFIED_LIMITED')actions.push({id:'limited',level:'info',
    title:'Đã xác minh file Java và các bộ kiểm tra đang bật',
    detail:'Kết quả chỉ xác nhận phạm vi bộ kiểm tra đã chạy. Phân giải symbol, luồng dữ liệu, độ chính xác và bảo mật chuyên sâu vẫn cần kiểm thử; 0 tín hiệu không chứng minh an toàn.'})
  return actions
}
