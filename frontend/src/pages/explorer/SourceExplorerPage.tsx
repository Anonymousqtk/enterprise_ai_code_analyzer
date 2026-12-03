import { useEffect, useState } from 'react'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'
import { organizations, projects, type Organization, type Project } from '../../features/workspace/api/workspace'
import { snapshots, type SourceSnapshot } from '../../features/ingestion/api/sources'
import * as explorer from '../../features/explorer/api/explorer'
import type { SourceIndex } from '../../features/explorer/api/explorer'
import { isUuid } from '../../features/iam/api/iam'
import { SourceTree } from './SourceTree'
import './source-explorer.css'

export function SourceExplorerPage(){
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectList,setProjectList]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [snapshot,setSnapshot]=useState('')
  const [sources,setSources]=useState<SourceSnapshot[]>([])
  const [index,setIndex]=useState<SourceIndex|null>(null)
  const [selected,setSelected]=useState('')
  const [loading,setLoading]=useState(false)
  const [building,setBuilding]=useState(false)
  const [notice,setNotice]=useState('')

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
    if(!isUuid(org)){setProjectList([]);return}
    const controller=new AbortController()
    projects(org,controller.signal).then(values=>{
      if(!controller.signal.aborted)setProjectList(values)
    }).catch(()=>{if(!controller.signal.aborted)setProjectList([])})
    return ()=>controller.abort()
  },[org])
  useEffect(()=>{
    setIndex(null);setSources([])
    if(!isUuid(org)||!isUuid(project))return
    const controller=new AbortController()
    snapshots(org,project,controller.signal).then(values=>{
      if(!controller.signal.aborted){
        setSources(values)
        setSnapshot(current=>values.some(v=>v.id===current)?current:values[0]?.id??'')
      }
    }).catch(error=>{
      if(!controller.signal.aborted)setNotice(error instanceof Error?error.message:'Không đọc được snapshots')
    })
    return ()=>controller.abort()
  },[org,project])
  useEffect(()=>{
    setIndex(null);setSelected('')
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot))return
    const controller=new AbortController()
    setLoading(true);setNotice('')
    explorer.readIndex(org,project,snapshot,controller.signal).then(data=>{
      if(!controller.signal.aborted){setIndex(data);setLoading(false)}
    }).catch(error=>{
      if(!controller.signal.aborted){
        setLoading(false)
        if(!(error instanceof explorer.ExplorerApiError && error.status===404))
          setNotice(error instanceof Error?error.message:'Không đọc được index')
      }
    })
    return ()=>controller.abort()
  },[org,project,snapshot])

  async function build(){
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot)){
      setNotice('Chọn Organization, Project và Snapshot hợp lệ.')
      return
    }
    setBuilding(true);setNotice('')
    try{
      const value=await explorer.buildIndex(org,project,snapshot)
      setIndex(value);setSelected('')
      setNotice('Đã lập chỉ mục cho snapshot. Chưa chạy analyzer hoặc AI.')
    }catch(error){
      setNotice(error instanceof Error?error.message:'Không thể lập chỉ mục.')
    }finally{setBuilding(false)}
  }
  const file=index?.files.find(value=>value.path===selected)
  const imports=index?.dependencies.filter(value=>value.filePath===selected)??[]

  return <main className="dashboard" id="main" aria-labelledby="explorer-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P07 · SOURCE EXPLORER</div>
      <h1 id="explorer-title">Source <span>Explorer</span></h1>
      <p>Nhận diện ngôn ngữ, cấu trúc thư mục và tham chiếu import từ snapshot P06.</p>
    </div><StatusPill tone="neutral">READ-ONLY INDEX</StatusPill></section>
    <section className="panel explorer-context">
      <div className="micro-label">01 / CHOOSE SNAPSHOT</div>
      <div className="explorer-choices">
        <label>Organization UUID
          <input list="explorer-orgs" value={org} onChange={event=>{
            setOrg(event.target.value);setProject('');setSnapshot('')
          }} placeholder="Organization UUID"/>
          <datalist id="explorer-orgs">{orgs.map(o=><option key={o.id} value={o.id}>{o.name}</option>)}</datalist>
        </label>
        <label>Project UUID
          <input list="explorer-projects" value={project} onChange={event=>{
            setProject(event.target.value);setSnapshot('')
          }} placeholder="Project UUID"/>
          <datalist id="explorer-projects">{projectList.map(p=><option key={p.id} value={p.id}>{p.name}</option>)}</datalist>
        </label>
        <label>Snapshot từ P06
          <select value={snapshot} onChange={event=>setSnapshot(event.target.value)}>
            <option value="">Chọn snapshot</option>
            {sources.map(source=><option key={source.id} value={source.id}>
              {source.displayName} · {source.id.slice(0,8)}
            </option>)}
          </select>
        </label>
      </div>
      {sources.length===0&&<p className="explorer-muted">Chưa có snapshot trong Project. Hãy upload tại Code Analysis (P06).</p>}
      <button className="explorer-index-button" disabled={building||loading||!isUuid(snapshot)}
        onClick={()=>{void build()}} type="button">
        <Icon name="scan" size={16}/> {building?'Đang lập chỉ mục…':index?'Đọc lại chỉ mục':'Lập chỉ mục snapshot'}
      </button>
      {notice&&<p role="status" className="explorer-notice">{notice}</p>}
      {loading&&<p role="status">Đang tải chỉ mục...</p>}
      {!index&&!loading&&isUuid(snapshot)&&<p className="explorer-muted">
        Snapshot đã cách ly nhưng chưa được lập chỉ mục. Bấm “Lập chỉ mục snapshot”.
      </p>}
    </section>
    {index&&<>
      <section className="explorer-kpis" aria-label="Thống kê mã nguồn">
        <article className="panel"><span>Files</span><strong>{index.fileCount}</strong></article>
        <article className="panel"><span>Lines</span><strong>{index.lineCount}</strong></article>
        <article className="panel"><span>Languages</span><strong>{index.languages.length}</strong></article>
        <article className="panel"><span>References</span><strong>{index.dependencyCount}</strong></article>
      </section>
      <section className="explorer-columns">
        <article className="panel"><div className="micro-label">02 / FILE TREE</div>
          <h2>Cây thư mục</h2>
          <SourceTree files={index.files} selected={selected} onSelect={setSelected}/>
        </article>
        <div className="explorer-details">
          <section className="panel"><div className="micro-label">03 / LANGUAGES</div>
            <h2>Phân bố ngôn ngữ</h2>
            {index.languages.map(lang=><div className="explorer-language" key={lang.language}>
              <span>{lang.language}</span><strong>{lang.files} file · {lang.lines} dòng</strong>
              <div className="explorer-track"><div style={{width:(100*lang.files/index.fileCount)+'%'}}/></div>
            </div>)}
          </section>
          <section className="panel"><div className="micro-label">04 / FILE METADATA</div>
            <h2>{file?file.path:'Chọn tệp từ cây thư mục'}</h2>
            {file?<><p>{file.language} · {file.lineCount} dòng · {file.byteCount} bytes · {file.symbolCount} khai báo</p>
              {file.truncated&&<p className="explorer-muted">Phân tích khai báo chỉ dùng 128 KiB đầu tệp.</p>}
              <h3>Imports / manifest references ({imports.length})</h3>
              {imports.length?<ul>{imports.map(item=><li key={item.kind+item.reference}>
                <code>{item.reference}</code> <small>{item.kind}</small>
              </li>)}</ul>:<p>Không phát hiện tham chiếu.</p>}
            </>:<p className="explorer-muted">Không hiển thị hoặc thực thi mã nguồn.</p>}
          </section>
        </div>
      </section>
      <p className="explorer-muted">Chỉ mục lexical P07; không phải kết quả kiểm tra bảo mật, độ đúng logic hoặc AI review.</p>
    </>}
    <footer className="dashboard-footer"><span>P07 · project-scoped metadata only</span>
      <span>P08 plugin sandbox · planned</span></footer>
  </main>
}
