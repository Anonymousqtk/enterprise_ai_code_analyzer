import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type {ExternalEngineId,ExternalEngineConfig,ExternalEngineRun,
  ExternalEngineFinding} from '../../features/javaanalysis/api/javaAnalysis'

const dependencyReasons:Record<string,string>={
  DEPENDENCY_WORKER_DISABLED:'Worker chưa bật. Thiết lập P10_DEPENDENCY_CHECK_ENABLED=true.',
  DEPENDENCY_IMAGE_DIGEST_REQUIRED:'Chưa cấu hình Docker image OWASP được ghim SHA-256.',
  DEPENDENCY_DATABASE_REQUIRED:'Chưa cấu hình thư mục dữ liệu NVD.',
  DEPENDENCY_DATABASE_NOT_POPULATED:'Chưa có cơ sở dữ liệu CVE odc.mv.db. Cần chuẩn bị cache NVD.',
  DEPENDENCY_DATABASE_UNAVAILABLE:'Không đọc được cơ sở dữ liệu CVE.',
  DEPENDENCY_DATABASE_LOCKED:'OWASP không mở được cơ sở dữ liệu CVE vì đang bị khóa. Kiểm tra có lượt cập nhật NVD hoặc OWASP khác đang dùng chung cache.',
  DEPENDENCY_DATABASE_OPEN_FAILED:'OWASP không mở được cơ sở dữ liệu CVE. Kiểm tra tương thích phiên bản NVD cache, tình trạng file H2 và log worker.',
  DEPENDENCY_ENGINE_PERMISSION_DENIED:'OWASP bị từ chối quyền truy cập file hoặc thư mục Docker. Kiểm tra đường dẫn mount và quyền ghi trên NVD cache/output.',
  DEPENDENCY_ENGINE_OUT_OF_MEMORY:'OWASP đã hết bộ nhớ JVM. Kiểm tra giới hạn RAM Docker và JVM.',
  DEPENDENCY_ENGINE_UNSUPPORTED_OPTION:'Phiên bản OWASP không hỗ trợ một tùy chọn của worker. Kiểm tra phiên bản image được ghim.',
  DEPENDENCY_ENGINE_LOG_LIMIT:'Log lỗi OWASP quá lớn nên bị giới hạn; kiểm tra trực tiếp log của phiên chạy cô lập.',
  DEPENDENCY_IMAGE_NOT_LOCAL:'Docker chưa có image OWASP được phê duyệt.',
  DOCKER_UNAVAILABLE:'Không kết nối được Docker Desktop.',
  NO_DEPENDENCY_ARTIFACTS:'Snapshot không chứa POM/JAR/WAR/Gradle để quét.',
  DEPENDENCY_MANIFESTS_ONLY:'Snapshot chỉ có manifest. Cần bật Maven resolver offline hoặc nhập báo cáo OWASP JSON đã quét.',
  MAVEN_ROOT_POM_REQUIRED:'Chưa có pom.xml ở thư mục gốc snapshot hoặc đây là dự án Gradle. Maven resolver hiện chỉ hỗ trợ root POM; Gradle dùng báo cáo plugin JSON.',
  MAVEN_RESOLVER_IMAGE_DIGEST_REQUIRED:'Chưa cấu hình P10_DEPENDENCY_CHECK_MAVEN_IMAGE bằng digest Docker image Maven được phê duyệt.',
  MAVEN_OFFLINE_CACHE_REQUIRED:'Chưa có Maven cache offline. Chạy script setup-p10-maven-offline-resolver.ps1 trên dự án đã kiểm tra.',
  MAVEN_OFFLINE_RESOLUTION_FAILED:'Maven offline thất bại, chưa phân loại được. Chạy script chuẩn bị cache trên đúng dự án có trong snapshot và xem lỗi Maven khi kiểm tra offline.',
  MAVEN_PARENT_POM_MISSING:'Maven báo không resolve được POM cha. Kiểm tra POM snapshot có cùng phiên bản với dự án chuẩn bị cache và xem lỗi chi tiết từ lệnh prewarm.',
  MAVEN_PARENT_CACHE_MISSING:'Parent POM của chính snapshot đang chọn không có trong cache của backend. Xem dòng “P10 Maven parent POM missing” trong cửa sổ backend để biết coordinates và expectedFile. So khớp với cache đã tải trên ổ C/F; không tải lại POM khác khi chưa xác minh.',
  MAVEN_PARENT_COORDINATES_UNRESOLVED:'POM khai báo tọa độ parent Maven chưa xác định được; kiểm tra biến phiên bản, groupId và artifactId.',
  MAVEN_PARENT_POM_INVALID:'Không phân tích an toàn được POM cha. Kiểm tra cấu trúc XML/DOCTYPE của snapshot.',
  MAVEN_MODULE_POM_MISSING:'Snapshot thiếu POM module được khai báo trong POM gốc. Tạo snapshot đầy đủ các POM module.',
  MAVEN_OFFLINE_PLUGIN_MISSING:'Cache Maven thiếu dependency plugin hoặc dependency của plugin. Chạy lại script chuẩn bị cache trên đúng dự án rồi xác minh offline.',
  MAVEN_OFFLINE_DEPENDENCY_MISSING:'Cache offline thiếu thư viện trực tiếp hoặc bắc cầu của snapshot. Chuẩn bị cache từ cùng phiên bản dự án, không dùng cache của backend khác.',
  MAVEN_CACHE_PERMISSION_DENIED:'Container không thể ghi/đọc đường dẫn Maven cần thiết. Kiểm tra quyền cache và thư mục output trong Docker Desktop.',
  MAVEN_INVALID_POM:'Maven không đọc được POM. Kiểm tra cú pháp XML, biến/profile và POM cha.',
  MAVEN_LOG_LIMIT_EXCEEDED:'Log Maven vượt giới hạn chẩn đoán; scan đã bị chặn an toàn.',
  MAVEN_RESOLVE_TIMEOUT:'Maven resolve vượt giới hạn thời gian.',
  MAVEN_RESOLVE_INTERRUPTED:'Maven resolve bị gián đoạn.',
  MAVEN_RESOLVED_ZERO_ARTIFACTS:'Maven chạy xong nhưng không xuất được JAR/WAR/EAR dependency để quét.',
  MAVEN_RESOLVED_ARTIFACT_LIMIT:'Số dependencies vượt giới hạn an toàn của worker.',
  NO_COMPONENT_IDENTITIES:'Engine đã quét các JAR/WAR/EAR nhưng không trích xuất được danh tính thư viện. Hãy cung cấp JAR dependency gốc có metadata Maven (pom.properties/pom.xml) hoặc báo cáo JSON từ Maven/Gradle plugin.',
  WORKER_TIMEOUT:'OWASP vượt thời gian xử lý cho phép.',
  DEPENDENCY_WORKER_UNAVAILABLE:'Worker không thể chuẩn bị dữ liệu hoặc thực thi.',
  DEPENDENCY_REPORT_MISSING:'Engine không tạo báo cáo JSON.',
  DEPENDENCY_REPORT_INVALID:'Báo cáo Dependency-Check trả về không hợp lệ.',
  DEPENDENCY_ENGINE_EXIT_14:'OWASP đã kết thúc với exit code 14 nhưng chưa phân loại được lỗi. Không được coi đây là lỗi Maven hay CVE; cần chẩn đoán stderr trong container.',
}
const explain=(code:string|null|undefined)=>code
  ?dependencyReasons[code]||code:'Không rõ nguyên nhân'

export function ExternalEnginePanel({engine,org,project,snapshot}:{
  engine:ExternalEngineId;org:string;project:string;snapshot:string
}){
  const [config,setConfig]=useState<ExternalEngineConfig|null>(null)
  const [runs,setRuns]=useState<ExternalEngineRun[]>([])
  const [selected,setSelected]=useState('')
  const [findings,setFindings]=useState<ExternalEngineFinding[]>([])
  const [busy,setBusy]=useState(false)
  const [scanMode,setScanMode]=useState<'scan'|'import'>('scan')
  const [error,setError]=useState('')
  const [message,setMessage]=useState('')
  const [file,setFile]=useState<File|null>(null)
  const active=isUuid(org)&&isUuid(project)
  useEffect(()=>{
    const abort=new AbortController()
    setConfig(null);setRuns([]);setSelected('');setFindings([]);setError('')
    if(!active)return
    Promise.all([api.externalEngineConfig(org,project,engine,abort.signal),
      api.externalEngineRuns(org,project,engine,abort.signal)])
      .then(([state,history])=>{
        if(abort.signal.aborted)return
        setConfig(state);setRuns(history)
        setSelected(history.find(run=>run.snapshotId===snapshot)?.id||'')
      }).catch(err=>{if(!abort.signal.aborted)setError(String(err))})
    return ()=>abort.abort()
  },[active,org,project,engine])
  useEffect(()=>{
    setSelected(runs.find(run=>run.snapshotId===snapshot)?.id||'')
  },[snapshot,runs])
  useEffect(()=>{
    const abort=new AbortController()
    setFindings([])
    if(!selected||!active)return
    api.externalEngineFindings(org,project,engine,selected,abort.signal)
      .then(items=>{if(!abort.signal.aborted)setFindings(items)})
      .catch(err=>{if(!abort.signal.aborted)setError(String(err))})
    return ()=>abort.abort()
  },[active,org,project,engine,selected])
  async function execute(){
    if(!active||!isUuid(snapshot)||busy||
      ((engine==='sonarqube'||scanMode==='scan')&&!config?.ready))return
    setError('');setMessage('');setBusy(true)
    try{
      let run:ExternalEngineRun
      if(engine==='sonarqube')run=await api.syncSonarQube(org,project,snapshot)
      else if(scanMode==='scan')run=await api.runDependencyCheck(org,project,snapshot)
      else{
        if(!file)throw new Error('Chọn báo cáo JSON từ OWASP Dependency-Check.')
        if(file.size>2_000_000)throw new Error('Báo cáo vượt giới hạn 2 MB.')
        run=await api.importDependencyCheck(org,project,snapshot,await file.text())
      }
      setRuns(current=>[run,...current]);setSelected(run.id)
      setMessage(run.status==='SUCCEEDED_LIMITED'
        ?'Đã chạy engine thực tế trên dependency artifacts. Chưa chứng nhận đầy đủ thư viện.'
        :run.status==='BLOCKED'||run.status==='FAILED'||run.status==='TIMED_OUT'
          ?'Không thể hoàn tất: '+explain(run.failureReason||run.status)
          :'Đã tiếp nhận bằng chứng ngoài; chưa xác minh độ bao phủ snapshot.')
    }catch(err){setError(err instanceof Error?err.message:String(err))}
    finally{setBusy(false)}
  }
  const sonar=engine==='sonarqube'
  return <section className="panel p10-source-card" aria-label={sonar?'SonarQube Java':'OWASP Dependency-Check'}>
    <div className="p10-source-top">
      <h3>{sonar?'SonarQube Java':'OWASP Dependency-Check'}</h3>
      <span className="p10-tag p10-tag--warn">Phụ thuộc · Giới hạn xác minh</span>
      <p>{sonar?'Đồng bộ issues từ SonarQube Server đã chạy phân tích ngoài hệ thống.'
        :'Tự động resolve Maven offline từ pom.xml khi được cấu hình, quét artifacts hoặc nhập báo cáo OWASP JSON. Gradle hiện cần báo cáo plugin.'}</p>
    </div>
    <p className="p10-source-explanation">{config?.limitation||
      'Đang tải khả năng tích hợp.'}</p>
    {!config?.ready&&<div role="status" className="p10-source-feedback">
      <p>{explain(config?.reason||'Chưa cấu hình')}</p>
      {!sonar&&<p>Để tạo dữ liệu CVE trên Windows, chạy lệnh PowerShell
        bên dưới từ thư mục dự án, sau đó khởi động lại backend:
        <code> .\\scripts\\dev\\setup-p15-dependency-cache.ps1 -UpdateDatabase -ApproveNetworkUpdate -ApproveImagePull</code>
        . Hoặc chuyển sang Nhập báo cáo JSON có sẵn.</p>}
      {!sonar&&<a href="https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/blob/feat/p10-java-analysis/docs/guides/P15_DEPENDENCY_CHECK_WORKER_WINDOWS.md"
        target="_blank" rel="noopener noreferrer">Hướng dẫn chuẩn bị NVD cache</a>}
    </div>}
    {!sonar&&<div className="p10-source-history-label">
      <label><input type="radio" name="dependency-mode" checked={scanMode==='scan'}
        onChange={()=>setScanMode('scan')}/> Quét dependency artifacts từ snapshot</label>
      <label><input type="radio" name="dependency-mode" checked={scanMode==='import'}
        onChange={()=>setScanMode('import')}/> Nhập báo cáo JSON có sẵn</label>
      {scanMode==='import'&&<label>Báo cáo Dependency-Check (.json)
        <input type="file" accept=".json,application/json"
          onChange={e=>setFile(e.target.files?.[0]||null)}/></label>}
    </div>}
    <button type="button" className="p10-primary p10-source-run"
      disabled={busy||!active||!isUuid(snapshot)||
        (sonar?!config?.ready:scanMode==='scan'?!config?.ready:!file)}
      onClick={()=>void execute()}>
      {busy?'Đang chạy, chờ kết quả engine…':sonar?'Đồng bộ SonarQube':
        scanMode==='scan'?'Chạy OWASP Dependency-Check':'Nhập báo cáo JSON'}
    </button>
    {busy&&<div role="status" aria-live="polite">
      <progress aria-label="OWASP / SonarQube đang xử lý"/>
      <span>Đang xử lý bằng engine; chưa có phần trăm chính xác từ công cụ.</span>
    </div>}
    {error&&<p role="alert" className="p10-source-feedback p10-source-feedback--error">{error}</p>}
    {message&&<p role="status" className="p10-source-feedback">{message}</p>}
    {!sonar&&runs.find(run=>run.id===selected)?.failureReason==='MAVEN_PARENT_CACHE_MISSING'&&
      <p className="p10-source-feedback">Lượt quét này đã dừng trước khi chạy Maven. Kiểm tra log backend mới nhất với cụm <code>P10 Maven parent POM missing</code>, dùng <code>expectedFile</code> để xác định chính xác parent POM và cache còn thiếu.</p>}
    <details className="p10-source-details">
      <summary>Chi tiết, kết quả và lịch sử</summary>
      <div className="p10-source-detail-body">
        <label htmlFor={'external-'+engine}>Lượt tiếp nhận</label>
        <select id={'external-'+engine} value={selected}
          onChange={e=>setSelected(e.target.value)}>
          <option value="">Chưa có lượt được chọn</option>
          {runs.filter(run=>run.snapshotId===snapshot).map(run=>
            <option key={run.id} value={run.id}>
              {new Date(run.createdAt).toLocaleString('vi-VN')} · {run.status} · {run.findingCount} tín hiệu
            </option>)}
        </select>
        <p>Chỉ ghi nhận CVE và dependency artifacts đã cung cấp; không cộng vào số file Java đã quét.</p>
        {runs.find(run=>run.id===selected)?.artifactCount? <p>
          Dependency artifacts đã đưa vào engine: {runs.find(run=>run.id===selected)?.artifactCount}
        </p>:null}
        {runs.find(run=>run.id===selected)?.failureReason&&
          <p role="status">{explain(runs.find(run=>run.id===selected)?.failureReason)}</p>}
        <div className="p10-table-scroll"><table className="p10-table">
          <thead><tr><th>Rule / CVE</th><th>Mức độ</th><th>Thành phần</th></tr></thead>
          <tbody>{findings.slice(0,100).map((item,i)=><tr key={i}>
            <td><strong>{item.rule}</strong></td><td>{item.severity}</td>
            <td><code>{item.path}</code></td>
          </tr>)}
          {findings.length===0&&<tr><td colSpan={3}>
            Chưa có findings; không có nghĩa hệ thống an toàn.
          </td></tr>}</tbody>
        </table></div>
        {findings.length>100&&<p>Hiển thị 100/{findings.length} findings đầu tiên.</p>}
      </div>
    </details>
  </section>
}
