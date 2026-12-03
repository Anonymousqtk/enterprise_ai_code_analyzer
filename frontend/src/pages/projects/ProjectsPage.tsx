import { useEffect, useState } from 'react'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/workspace/api/workspace'
import type { Organization, Project } from '../../features/workspace/api/workspace'
import './projects.css'

export function ProjectsPage() {
  const [organizations,setOrganizations]=useState<Organization[]>([])
  const [org,setOrg]=useState('')
  const [manualOrg,setManualOrg]=useState('')
  const [selected,setSelected]=useState<Organization|null>(null)
  const [rows,setRows]=useState<Project[]>([])
  const [loading,setLoading]=useState(true)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const [busy,setBusy]=useState(false)
  const [revision,setRevision]=useState(0)
  const [newName,setNewName]=useState('')
  const [newDescription,setNewDescription]=useState('')
  const [orgName,setOrgName]=useState('')
  const [editing,setEditing]=useState<Project|null>(null)

  useEffect(()=>{
    const controller=new AbortController()
    setLoading(true)
    api.organizations(controller.signal).then(values=>{
      if(controller.signal.aborted) return
      setOrganizations(values)
      setOrg(current=>current||values[0]?.id||'')
      setLoading(false)
    }).catch(reason=>{
      if(controller.signal.aborted)return
      setLoading(false)
      setError(reason instanceof Error?reason.message:'Không thể tải tổ chức')
    })
    return ()=>controller.abort()
  },[revision])

  useEffect(()=>{
    if(!org){setRows([]);setSelected(null);return}
    const controller=new AbortController()
    setLoading(true);setError('')
    Promise.all([api.organization(org,controller.signal),
      api.projects(org,controller.signal)]).then(([o,p])=>{
        if(controller.signal.aborted)return
        setSelected(o);setOrgName(o.name);setRows(p);setLoading(false)
      }).catch(reason=>{
        if(controller.signal.aborted)return
        setSelected(null);setRows([]);setLoading(false)
        setError(reason instanceof Error?reason.message:'Không có quyền xem dự án')
      })
    return ()=>controller.abort()
  },[org,revision])

  async function execute(action:()=>Promise<unknown>,message:string) {
    setBusy(true);setNotice('')
    try {
      await action()
      setNotice(message);setEditing(null)
      setRevision(rev=>rev+1)
    } catch(reason) {
      setNotice(reason instanceof Error?reason.message:'Không thể lưu')
    } finally {setBusy(false)}
  }
  const create=(event:React.FormEvent)=>{
    event.preventDefault()
    const name=newName.trim(),description=newDescription.trim()
    if(!org||!name)return
    void execute(()=>api.createProject(org,{name,description}),
      'Đã tạo dự án và ghi audit.')
    setNewName('');setNewDescription('')
  }
  const rename=(event:React.FormEvent)=>{
    event.preventDefault()
    if(!org||!selected)return
    void execute(()=>api.renameOrganization(org,orgName.trim(),selected.version),
      'Đã cập nhật tên tổ chức.')
  }
  const save=(event:React.FormEvent)=>{
    event.preventDefault()
    if(!org||!editing)return
    const item=editing
    void execute(()=>api.updateProject(org,item,{
      name:item.name.trim(),description:item.description??'',
    }),'Đã cập nhật dự án.')
  }
  return <main className="dashboard" id="main" aria-labelledby="projects-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P05 · ORGANIZATION & PROJECT LIFECYCLE</div>
      <h1 id="projects-title">Projects <span>& Organizations</span></h1>
      <p>Tổ chức và dự án thực từ PostgreSQL. Quyền được xác minh tại backend theo OIDC và IAM.</p>
    </div><StatusPill tone="neutral">P05 · Tenant scoped</StatusPill></section>
    <section className="panel projects-context">
      <div><div className="micro-label">MY ORGANIZATIONS</div>
        <h2>Không gian làm việc</h2>
        <p>Danh sách lấy từ membership hợp lệ trong PostgreSQL. Tài khoản chưa có role không thấy tổ chức.</p>
      </div>
      <label htmlFor="projects-org">Chọn tổ chức</label>
      <select id="projects-org" value={org} onChange={e=>setOrg(e.target.value)}>
        <option value="">Chọn tổ chức</option>
        {organizations.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}
      </select>
      <form onSubmit={e=>{e.preventDefault();if(isUuid(manualOrg))setOrg(manualOrg);else setNotice('Organization ID phải là UUID')}}>
        <label htmlFor="manual-org">Hoặc nhập Organization UUID</label>
        <input id="manual-org" value={manualOrg} onChange={e=>setManualOrg(e.target.value.trim())}
          placeholder="UUID từ local_rbac.py show"/>
        <button type="submit">Mở</button>
      </form>
    </section>
    {notice&&<p className="projects-notice" role="status">{notice}</p>}
    {loading&&<section className="iam-empty" role="status">Đang tải dữ liệu tổ chức và dự án…</section>}
    {error&&<section className="iam-empty" role="alert"><strong>Không thể truy cập</strong>
      <span>{error}</span><button type="button" onClick={()=>setRevision(n=>n+1)}>Thử lại</button></section>}
    {!loading&&!org&&!error&&<section className="iam-empty">
      <Icon name="layers" size={30}/><strong>Không có tổ chức được cấp quyền</strong>
      <span>Chạy bootstrap P03 với Subject thật. Không có quyền mặc định trong hệ thống.</span>
    </section>}
    {!loading&&selected&&!error&&<>
      <section className="projects-summary">
        <article className="panel"><div className="micro-label">ORGANIZATION ID</div><strong>{selected.id}</strong>
          <small>Version {selected.version}</small></article>
        <article className="panel"><div className="micro-label">ACTIVE PROJECTS</div>
          <strong>{rows.length}</strong><small>Chỉ dự án trong tổ chức đang chọn</small></article>
      </section>
      <section className="projects-columns">
        <article className="panel">
          <div className="micro-label">PROJECT REGISTRY</div><h2>Danh sách dự án</h2>
          <div className="projects-table-wrap"><table className="projects-table">
            <thead><tr><th>Dự án</th><th>Mô tả</th><th>Phiên bản</th><th>Thao tác</th></tr></thead>
            <tbody>{rows.map(item=><tr key={item.id}>
              <td><strong>{item.name}</strong><small>{item.id}</small></td>
              <td>{item.description||'—'}</td><td>v{item.version}</td>
              <td><button type="button" onClick={()=>setEditing(item)}>Sửa</button>
                <button type="button" disabled={busy} onClick={()=>{
                  if(window.confirm('Vô hiệu hóa dự án? Dữ liệu IAM lịch sử được giữ lại.'))
                    void execute(()=>api.deactivateProject(org,item),'Đã vô hiệu hóa dự án.')
                }}>Tắt</button></td>
            </tr>)}
            {!rows.length&&<tr><td colSpan={4}>Chưa có dự án hoạt động trong tổ chức.</td></tr>}
            </tbody></table></div>
          {editing&&<form className="projects-form" onSubmit={save}>
            <h3>Chỉnh sửa dự án</h3><label htmlFor="project-edit-name">Tên dự án</label>
            <input id="project-edit-name" required maxLength={160} value={editing.name}
              onChange={e=>setEditing({...editing,name:e.target.value})}/>
            <label htmlFor="project-edit-description">Mô tả</label>
            <input id="project-edit-description" maxLength={500}
              value={editing.description||''}
              onChange={e=>setEditing({...editing,description:e.target.value})}/>
            <button type="submit" disabled={busy}>Lưu phiên bản v{editing.version}</button>
            <button type="button" onClick={()=>setEditing(null)}>Hủy</button>
          </form>}
        </article>
        <div className="projects-sidebar">
          <section className="panel">
            <div className="micro-label">CREATE PROJECT</div><h2>Thêm dự án</h2>
            <form className="projects-form" onSubmit={create}>
              <label htmlFor="project-new-name">Tên dự án</label>
              <input id="project-new-name" value={newName} required maxLength={160}
                onChange={e=>setNewName(e.target.value)}/>
              <label htmlFor="project-new-description">Mô tả</label>
              <input id="project-new-description" maxLength={500}
                value={newDescription} onChange={e=>setNewDescription(e.target.value)}/>
              <button type="submit" disabled={busy}>Tạo dự án</button>
            </form>
          </section>
          <section className="panel">
            <div className="micro-label">ORGANIZATION DETAILS</div><h2>Đổi tên tổ chức</h2>
            <form className="projects-form" onSubmit={rename}>
              <label htmlFor="organization-name">Tên</label>
              <input id="organization-name" value={orgName} required maxLength={160}
                onChange={e=>setOrgName(e.target.value)}/>
              <button type="submit" disabled={busy}>Lưu tên tổ chức</button>
            </form>
          </section>
        </div>
      </section>
    </>}
    <footer className="dashboard-footer"><span>P05 · Strict organization/project boundaries</span>
      <span>P06 ingestion not implemented</span></footer>
  </main>
}
