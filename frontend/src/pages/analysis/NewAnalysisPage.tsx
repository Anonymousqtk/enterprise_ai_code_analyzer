import { useEffect, useState } from 'react'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'
import { isUuid } from '../../features/iam/api/iam'
import { organizations, projects, type Organization, type Project } from '../../features/workspace/api/workspace'
import * as source from '../../features/ingestion/api/sources'
import type { SourceKind, SourceSnapshot } from '../../features/ingestion/api/sources'
import './new-analysis.css'

type Mode = 'UPLOAD' | 'SNIPPET' | 'GITHUB'

export function NewAnalysisPage() {
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectList,setProjectList]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [mode,setMode]=useState<Mode>('UPLOAD')
  const [file,setFile]=useState<File|null>(null)
  const [snippetName,setSnippetName]=useState('Example.java')
  const [code,setCode]=useState('')
  const [owner,setOwner]=useState('')
  const [repo,setRepo]=useState('')
  const [sha,setSha]=useState('')
  const [rows,setRows]=useState<SourceSnapshot[]>([])
  const [busy,setBusy]=useState(false)
  const [loading,setLoading]=useState(false)
  const [notice,setNotice]=useState('')
  const [revision,setRevision]=useState(0)

  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(values=>{
      if(controller.signal.aborted)return
      setOrgs(values);setOrg(current=>current||values[0]?.id||'')
    }).catch(()=>{/* Allow manually entered UUID for project-scoped principals. */})
    return ()=>controller.abort()
  },[])
  useEffect(()=>{
    if(!isUuid(org)){setProjectList([]);return}
    const controller=new AbortController()
    projects(org,controller.signal).then(values=>{
      if(!controller.signal.aborted)setProjectList(values)
    }).catch(()=>{if(!controller.signal.aborted)setProjectList([])})
    return ()=>controller.abort()
  },[org])
  useEffect(()=>{
    if(!isUuid(org)||!isUuid(project)){setRows([]);return}
    const controller=new AbortController()
    setLoading(true)
    source.snapshots(org,project,controller.signal).then(values=>{
      if(!controller.signal.aborted){setRows(values);setLoading(false)}
    }).catch(error=>{
      if(!controller.signal.aborted){
        setNotice(error instanceof Error?error.message:'Không tải được snapshots')
        setLoading(false)
      }
    })
    return ()=>controller.abort()
  },[org,project,revision])

  async function submit(event:React.FormEvent) {
    event.preventDefault()
    if(!isUuid(org)||!isUuid(project)){
      setNotice('Organization ID và Project ID phải là UUID hợp lệ.')
      return
    }
    if(mode==='UPLOAD'&&(!file||file.size>2097152)){
      setNotice('Chọn một tệp không quá 2 MiB.')
      return
    }
    setBusy(true);setNotice('')
    try {
      const result=mode==='UPLOAD'
        ? await source.upload(org,project,file!)
        :mode==='SNIPPET'
          ? await source.snippet(org,project,snippetName.trim(),code)
          :await source.github(org,project,{
            owner:owner.trim(),repository:repo.trim(),commitSha:sha.trim(),
          })
      setNotice('Snapshot '+result.id+' đã cách ly an toàn. Chưa chạy phân tích mã.')
      setRevision(n=>n+1)
    } catch(error) {
      setNotice(error instanceof Error?error.message:'Không tiếp nhận được mã nguồn.')
    } finally {setBusy(false)}
  }

  return <main className="dashboard" id="main" aria-labelledby="ingestion-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P06 · SAFE SOURCE INTAKE</div>
      <h1 id="ingestion-title">New <span>Analysis</span></h1>
      <p>Tiếp nhận mã nguồn và tạo snapshot cách ly. Chưa thực thi build, scanner hoặc AI analysis.</p>
    </div><StatusPill tone="warning">QUARANTINE FIRST</StatusPill></section>
    <section className="analysis-intro">
      <div><span className="micro-label">SECURE INTAKE</span>
        <h2>Bring your code.<br/><em>Keep the boundary.</em></h2>
        <p>ZIP, tệp mã nguồn, snippet hoặc GitHub public commit. Mỗi snapshot đều phải được backend xác nhận phạm vi Project.</p>
      </div><Icon name="shield" size={72}/></section>
    <section className="panel analysis-scope">
      <div className="micro-label">01 / RESOURCE SCOPE</div><h2>Chọn tổ chức và dự án</h2>
      <div className="analysis-grid">
        <div><label htmlFor="analysis-org">Organization ID</label>
          <input id="analysis-org" list="analysis-orgs" value={org}
            onChange={e=>{setOrg(e.target.value);setProject('')}}
            placeholder="Organization UUID" required/>
          <datalist id="analysis-orgs">{orgs.map(o=><option key={o.id} value={o.id}>{o.name}</option>)}</datalist>
        </div>
        <div><label htmlFor="analysis-project">Project ID</label>
          <input id="analysis-project" list="analysis-projects" value={project}
            onChange={e=>setProject(e.target.value)} placeholder="Project UUID" required/>
          <datalist id="analysis-projects">{projectList.map(p=><option key={p.id} value={p.id}>{p.name}</option>)}</datalist>
        </div>
      </div>
      <p className="analysis-help">Nếu bạn chỉ có quyền trong một Project, hãy nhập trực tiếp 2 UUID từ P05. Danh sách tổ chức có thể không hiển thị cho thành viên chỉ thuộc một dự án.</p>
    </section>
    <section className="panel analysis-import">
      <div className="micro-label">02 / SOURCE INPUT</div><h2>Chọn phương thức tiếp nhận</h2>
      <div className="analysis-tabs" role="group" aria-label="Loại mã nguồn">
        {([['UPLOAD','Tệp / ZIP'],['SNIPPET','Snippet'],['GITHUB','GitHub public']] as const)
          .map(([value,label])=><button type="button" key={value}
            aria-pressed={mode===value} className={mode===value?'active':''}
            onClick={()=>{setMode(value);setNotice('')}}>{label}</button>)}
      </div>
      <form className="analysis-form" onSubmit={e=>{void submit(e)}}>
        {mode==='UPLOAD'&&<div>
          <label htmlFor="analysis-file">Tệp mã nguồn hoặc ZIP (tối đa 2 MiB)</label>
          <input id="analysis-file" type="file" required
            onChange={e=>setFile(e.target.files?.[0]??null)}/>
          <p>ZIP được kiểm tra path traversal và kích thước giải nén, không giải nén hay chạy trên API.</p>
        </div>}
        {mode==='SNIPPET'&&<>
          <label htmlFor="snippet-name">Tên tệp (VD: Example.java)</label>
          <input id="snippet-name" required maxLength={180} value={snippetName}
            onChange={e=>setSnippetName(e.target.value)}/>
          <label htmlFor="snippet-code">Nội dung mã nguồn</label>
          <textarea id="snippet-code" rows={9} required spellCheck={false}
            value={code} onChange={e=>setCode(e.target.value)}/>
        </>}
        {mode==='GITHUB'&&<>
          <p>Chỉ repository công khai và commit SHA 40 ký tự. Không nhập URL tùy ý hoặc token.</p>
          <label htmlFor="github-owner">GitHub owner</label>
          <input id="github-owner" required value={owner} onChange={e=>setOwner(e.target.value)}/>
          <label htmlFor="github-repo">Repository</label>
          <input id="github-repo" required value={repo} onChange={e=>setRepo(e.target.value)}/>
          <label htmlFor="github-sha">Commit SHA (40 hex)</label>
          <input id="github-sha" required minLength={40} maxLength={40} value={sha}
            onChange={e=>setSha(e.target.value)} placeholder="40 ký tự hexadecimal"/>
        </>}
        <button disabled={busy} type="submit">
          {busy?'Đang kiểm tra và lưu…':'Tiếp nhận snapshot'} <Icon name="arrow" size={16}/>
        </button>
      </form>
      {notice&&<p className="analysis-notice" role="status">{notice}</p>}
    </section>
    <section className="panel analysis-history">
      <div className="micro-label">03 / INGESTION HISTORY</div><h2>Snapshots của dự án</h2>
      {loading&&<p role="status">Đang tải snapshots...</p>}
      <div className="analysis-table-wrap"><table><thead>
        <tr><th>Tên</th><th>Nguồn</th><th>SHA-256</th><th>Bytes</th><th>Trạng thái</th></tr>
      </thead><tbody>
        {rows.map(row=><tr key={row.id}>
          <td><strong>{row.displayName}</strong><small>{row.id}</small></td>
          <td>{row.kind}</td><td><code title={row.sha256}>{row.sha256.slice(0,16)}…</code></td>
          <td>{row.byteCount}</td><td><span className="analysis-quarantined">{row.state}</span></td>
        </tr>)}
        {!rows.length&&<tr><td colSpan={5}>Chưa có snapshot trong dự án. Chọn nguồn ở trên để bắt đầu.</td></tr>}
      </tbody></table></div>
    </section>
    <footer className="dashboard-footer"><span>P06 · Stored snapshots are quarantined and not executable</span>
      <span>Source Explorer and analyzers start in P07+</span></footer>
  </main>
}
