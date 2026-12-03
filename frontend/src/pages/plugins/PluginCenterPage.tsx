import { useEffect, useState } from 'react'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'
import { isUuid } from '../../features/iam/api/iam'
import { organizations,projects,type Organization,type Project } from '../../features/workspace/api/workspace'
import { snapshots,type SourceSnapshot } from '../../features/ingestion/api/sources'
import * as api from '../../features/plugins/api/plugins'
import type { Plugin,PluginRun,SandboxStatus } from '../../features/plugins/api/plugins'
import './plugin-center.css'

export function PluginCenterPage(){
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectList,setProjectList]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [plugins,setPlugins]=useState<Plugin[]>([])
  const [snapshotList,setSnapshotList]=useState<SourceSnapshot[]>([])
  const [snapshot,setSnapshot]=useState('')
  const [status,setStatus]=useState<SandboxStatus|null>(null)
  const [history,setHistory]=useState<PluginRun[]>([])
  const [pending,setPending]=useState(false)
  const [message,setMessage]=useState('')
  const [refresh,setRefresh]=useState(0)

  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(values=>{
      if(!controller.signal.aborted){
        setOrgs(values);setOrg(current=>current||values[0]?.id||'')
      }
    }).catch(()=>{})
    return ()=>controller.abort()
  },[])
  useEffect(()=>{
    setProjectList([])
    if(!isUuid(org))return
    const controller=new AbortController()
    projects(org,controller.signal).then(values=>{
      if(!controller.signal.aborted)setProjectList(values)
    }).catch(()=>{})
    return ()=>controller.abort()
  },[org])
  useEffect(()=>{
    setPlugins([]);setSnapshotList([]);setStatus(null);setHistory([])
    if(!isUuid(org)||!isUuid(project))return
    const controller=new AbortController()
    setMessage('')
    Promise.all([
      api.registry(org,project,controller.signal),
      api.sandbox(org,project,controller.signal),
      api.runs(org,project,controller.signal),
      snapshots(org,project,controller.signal),
    ]).then(([available,configuration,past,sources])=>{
      if(controller.signal.aborted)return
      setPlugins(available);setStatus(configuration);setHistory(past)
      setSnapshotList(sources)
      setSnapshot(current=>sources.some(s=>s.id===current)?current:sources[0]?.id??'')
    }).catch(error=>{
      if(!controller.signal.aborted)setMessage(error instanceof Error
        ?error.message:'Không thể tải registry')
    })
    return ()=>controller.abort()
  },[org,project,refresh])

  async function execute(pluginId:string){
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot)){
      setMessage('Chọn Organization, Project và snapshot hợp lệ.');return
    }
    setPending(true);setMessage('')
    try{
      const result=await api.run(org,project,pluginId,snapshot)
      setMessage(result.status==='PASS'
        ?'Probe metadata chạy trong sandbox thành công. Chưa phân tích source.'
        :result.status==='BLOCKED'
          ?'Sandbox bị khóa: '+result.reason
          :'Sandbox thất bại: '+result.reason)
      setRefresh(n=>n+1)
    }catch(error){
      setMessage(error instanceof Error?error.message:'Không thể chạy probe')
    }finally{setPending(false)}
  }
  return <main className="dashboard" id="main" aria-labelledby="plugins-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P08 · PLUGIN CENTER</div>
      <h1 id="plugins-title">Plugin <span>Center</span></h1>
      <p>Registry plugin đã phê duyệt, sandbox contract và lịch sử probe theo Project.</p>
    </div><StatusPill tone="neutral">CONTRACT-FIRST</StatusPill></section>
    <section className="panel p08-panel">
      <div className="micro-label">01 / PROJECT BOUNDARY</div>
      <h2>Phạm vi kiểm soát</h2>
      <div className="p08-filters">
        <label>Organization UUID
          <input list="p08-orgs" value={org} onChange={e=>{
            setOrg(e.target.value);setProject('');setSnapshot('')
          }} placeholder="Organization UUID"/>
          <datalist id="p08-orgs">{orgs.map(o=><option key={o.id} value={o.id}>{o.name}</option>)}</datalist>
        </label>
        <label>Project UUID
          <input list="p08-projects" value={project} onChange={e=>{
            setProject(e.target.value);setSnapshot('')
          }} placeholder="Project UUID"/>
          <datalist id="p08-projects">{projectList.map(p=><option key={p.id} value={p.id}>{p.name}</option>)}</datalist>
        </label>
        <label>Indexed snapshot P07
          <select value={snapshot} onChange={e=>setSnapshot(e.target.value)}>
            <option value="">Chọn snapshot</option>
            {snapshotList.map(item=><option value={item.id} key={item.id}>
              {item.displayName} · {item.id.slice(0,8)}
            </option>)}
          </select>
        </label>
      </div>
      <p className="p08-muted">Probe yêu cầu snapshot đã lập chỉ mục trong Source Explorer P07. Bạn có thể nhập UUID trực tiếp nếu danh sách tổ chức không hiển thị.</p>
      {message&&<p className="p08-notice" role="status">{message}</p>}
    </section>
    <section className="p08-grid">
      <article className="panel p08-panel">
        <div className="micro-label">02 / APPROVED REGISTRY</div>
        <h2>Plugins đã khai báo</h2>
        {plugins.map(plugin=><div className="p08-plugin" key={plugin.id}>
          <div className="p08-plugin-head"><strong>{plugin.displayName}</strong>
            <span>{plugin.trustState}</span></div>
          <p>{plugin.id} · v{plugin.version}</p>
          <p>Contract: <code>{plugin.capability}</code> · Coverage: {plugin.coverageLanguage}</p>
          <p>Chỉ nhận số file và số dòng từ chỉ mục P07. Không được cấp nội dung mã.</p>
          <button type="button" disabled={!plugin.enabled||pending||!isUuid(snapshot)}
            onClick={()=>{void execute(plugin.id)}}>
            <Icon name="scan" size={16}/> {pending?'Đang kiểm tra…':'Chạy metadata probe'}
          </button>
        </div>)}
        {plugins.length===0&&<p className="p08-muted">
          Chọn Project hợp lệ để xem registry được backend cấp quyền.</p>}
      </article>
      <article className="panel p08-panel">
        <div className="micro-label">03 / SANDBOX GUARANTEES</div>
        <h2>Trạng thái cách ly</h2>
        <div className="p08-state">
          <span>{status?.enabled?'Operator opt-in':'Disabled by default'}</span>
          <strong>{status?.enabled&&status.imagePinned?'CONFIGURED':'NOT READY'}</strong>
        </div>
        <p className="p08-muted">Docker image bắt buộc ghim theo SHA-256; container không có mạng, không mount source, không có quyền đặc biệt và bị giới hạn tài nguyên.</p>
        <dl>
          <dt>Runtime</dt><dd>{status?.runtime??'Chưa tải cấu hình'}</dd>
          <dt>Network / filesystem</dt><dd>{status?.networkPolicy??'—'}</dd>
          <dt>Input contract</dt><dd>{status?.inputPolicy??'—'}</dd>
        </dl>
        <p className="p08-muted">Nếu sandbox chưa cấu hình, thao tác chạy chỉ tạo bản ghi BLOCKED. Không chạy trên JVM backend hoặc tự động tải image.</p>
      </article>
    </section>
    <section className="panel p08-panel">
      <div className="micro-label">04 / AUDIT HISTORY</div>
      <h2>Lịch sử chạy probe</h2>
      <div className="p08-history"><table>
        <thead><tr><th>Thời điểm</th><th>Plugin</th><th>Snapshot</th>
          <th>Trạng thái</th><th>Files</th><th>Thời gian</th></tr></thead>
        <tbody>{history.map(run=><tr key={run.id}>
          <td>{new Date(run.createdAt).toLocaleString('vi-VN')}</td>
          <td>{run.pluginId}</td><td><code>{run.snapshotId.slice(0,8)}</code></td>
          <td>{run.status} · {run.reason}</td><td>{run.inputFiles}</td>
          <td>{run.durationMs} ms</td>
        </tr>)}
        {history.length===0&&<tr><td colSpan={6}>Chưa có lượt chạy trong Project.</td></tr>}
        </tbody>
      </table></div>
      <p className="p08-muted">PASS chỉ xác nhận metadata probe chạy trong sandbox. Không phải kết quả Java analysis hay bảo mật source.</p>
    </section>
    <footer className="dashboard-footer"><span>P08 · approved built-in probe only</span>
      <span>P09 rule policies · P10 Java analysis planned</span></footer>
  </main>
}
