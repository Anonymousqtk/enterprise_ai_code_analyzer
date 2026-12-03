import { useEffect,useState } from 'react'
import { organizations,projects,type Organization,type Project } from '../../features/workspace/api/workspace'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/policy/api/policies'
import type { Rule,RuleChoice,Profile,Revision } from '../../features/policy/api/policies'
import './policy-center.css'

const defaultChoices=(rules:Rule[]):RuleChoice[]=>rules.map(rule=>({
  ruleCode:rule.code,enabled:true,severity:rule.defaultSeverity,
}))
export function PolicyCenterPage(){
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectsList,setProjects]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [rules,setRules]=useState<Rule[]>([])
  const [profiles,setProfiles]=useState<Profile[]>([])
  const [selected,setSelected]=useState('')
  const [name,setName]=useState('Default Java Policy')
  const [choices,setChoices]=useState<RuleChoice[]>([])
  const [history,setHistory]=useState<Revision[]>([])
  const [pending,setPending]=useState(false)
  const [notice,setNotice]=useState('')
  const [orgRefresh,setOrgRefresh]=useState(0)
  const [orgError,setOrgError]=useState('')
  const [projectError,setProjectError]=useState('')
  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(items=>{
      if(!controller.signal.aborted){
        setOrgs(items);setOrg(value=>value||items[0]?.id||'');setOrgError('')
      }
    }).catch(error=>{
      if(!controller.signal.aborted)setOrgError(error instanceof Error
        ?'Không tải được danh sách tổ chức: '+error.message
        :'Không tải được danh sách tổ chức. Kiểm tra API /api/v1/organizations.')
    })
    return ()=>controller.abort()
  },[orgRefresh])
  useEffect(()=>{
    const controller=new AbortController()
    setProjects([]);setProject('');setProjectError('')
    if(isUuid(org))projects(org,controller.signal).then(items=>{
      if(!controller.signal.aborted)setProjects(items)
    }).catch(error=>{
      if(!controller.signal.aborted)setProjectError(error instanceof Error
        ?'Không tải được danh sách Project: '+error.message
        :'Không tải được danh sách Project.')
    })
    return ()=>controller.abort()
  },[org])
  useEffect(()=>{
    const controller=new AbortController()
    setRules([]);setProfiles([]);setChoices([]);setSelected('');setHistory([])
    if(!isUuid(org)||!isUuid(project))return
    Promise.all([api.rules(org,project,controller.signal),
      api.profiles(org,project,controller.signal)]).then(([available,saved])=>{
      if(controller.signal.aborted)return
      setRules(available);setProfiles(saved)
      setChoices(defaultChoices(available))
    }).catch(error=>{if(!controller.signal.aborted)setNotice(String(error))})
    return ()=>controller.abort()
  },[org,project])
  useEffect(()=>{
    const chosen=profiles.find(profile=>profile.id===selected)
    setChoices(chosen?chosen.rules:defaultChoices(rules))
    if(!chosen){setHistory([]);return}
    const controller=new AbortController()
    api.revisions(org,project,chosen.id,controller.signal)
      .then(items=>{if(!controller.signal.aborted)setHistory(items)})
      .catch(error=>{if(!controller.signal.aborted)setNotice(String(error))})
    return ()=>controller.abort()
  },[selected,profiles,rules,org,project])
  function edit(code:string,patch:Partial<RuleChoice>){
    setChoices(items=>items.map(item=>item.ruleCode===code?{...item,...patch}:item))
  }
  async function save(){
    if(!isUuid(org)||!isUuid(project)){setNotice('Hãy chọn Project hợp lệ.');return}
    const chosen=profiles.find(item=>item.id===selected)
    const trimmedName=name.trim()
    if(!chosen&&(!/^[\\p{L}0-9][\\p{L}0-9 ._()/-]*$/u.test(trimmedName)
      ||trimmedName.length<2||trimmedName.length>120)){
      setNotice('Tên policy phải dài 2–120 ký tự, bắt đầu bằng chữ/số. Có thể dùng tiếng Việt, dấu cách, chấm, gạch nối và ngoặc.')
      return
    }
    if(rules.length===0||choices.length!==rules.length
      ||new Set(choices.map(item=>item.ruleCode)).size!==rules.length
      ||choices.some(item=>!rules.some(rule=>rule.code===item.ruleCode)
        ||!['INFO','LOW','MEDIUM','HIGH','CRITICAL'].includes(item.severity))){
      setNotice('Danh mục quy tắc chưa đầy đủ hoặc có lựa chọn không hợp lệ. Hãy tải lại trang.')
      return
    }
    setPending(true);setNotice('')
    try{
      const result=chosen
        ?await api.update(org,project,chosen.id,chosen.currentVersion,choices)
        :await api.create(org,project,trimmedName,choices)
      setProfiles(current=>[...current.filter(item=>item.id!==result.id),result]
        .sort((a,b)=>a.name.localeCompare(b.name)))
      setSelected(result.id)
      setNotice('Đã lưu policy revision v'+result.currentVersion+'. Không chạy Java analyzer ở P09.')
    }catch(error){setNotice(error instanceof Error?error.message:String(error))}
    finally{setPending(false)}
  }
  const selectedProfile=profiles.find(item=>item.id===selected)
  return <main className="dashboard" id="main" aria-labelledby="policy-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P09 · RULE & POLICY CENTER</div>
      <h1 id="policy-title">Rule & <span>Policy Center</span></h1>
      <p>Cấu hình quy tắc theo Project với phiên bản và lịch sử bất biến; P10 mới thực thi Java analyzer.</p>
    </div></section>
    <section className="panel p09-panel">
      <div className="micro-label">01 / PROJECT SCOPE</div>
      <h2>Phạm vi chính sách</h2>
      <div className="p09-filters">
        <label>Organization UUID
          <input list="p09-orgs" value={org} onChange={e=>setOrg(e.target.value)}/>
          <datalist id="p09-orgs">{orgs.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}</datalist>
        </label>
        <label>Project UUID
          <input list="p09-projects" value={project} onChange={e=>setProject(e.target.value)}/>
          <datalist id="p09-projects">{projectsList.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}</datalist>
        </label>
      </div>
      {orgError&&<div className="p09-notice" role="alert">
        <span>{orgError} Bạn vẫn có thể sử dụng UUID đã biết nếu các API Project hoạt động.</span>
        <button type="button" onClick={()=>{setOrgError('');setOrgRefresh(v=>v+1)}}>
          Thử tải lại tổ chức
        </button>
      </div>}
      {projectError&&<p role="alert" className="p09-notice">{projectError}</p>}
      {notice&&<p role="status" className="p09-notice">{notice}</p>}
    </section>
    <section className="p09-layout">
      <section className="panel p09-panel">
        <div className="micro-label">02 / VERSIONED PROFILES</div>
        <h2>Hồ sơ chính sách</h2>
        <label>Chọn hồ sơ hoặc tạo mới
          <select value={selected} onChange={e=>setSelected(e.target.value)}>
            <option value="">+ Tạo hồ sơ mới</option>
            {profiles.map(item=><option key={item.id} value={item.id}>
              {item.name} · v{item.currentVersion}
            </option>)}
          </select>
        </label>
        {!selectedProfile&&<label>Tên hồ sơ
          <input maxLength={120} value={name} onChange={e=>setName(e.target.value)}
            aria-describedby="p09-name-help"/>
          <small id="p09-name-help">2–120 ký tự; có thể dùng tên tiếng Việt, dấu chấm, ngoặc. Ví dụ: Java Quality (v2).</small>
        </label>}
        <p className="p09-muted">Owner/Manager có quyền lưu phiên bản. Viewer chỉ được xem. Mỗi lần cập nhật tạo một revision mới, không sửa lịch sử cũ.</p>
        <button type="button" disabled={pending||rules.length===0||!isUuid(project)}
          onClick={()=>void save()}>{pending?'Đang lưu…':selectedProfile?'Lưu phiên bản mới':'Tạo hồ sơ'}</button>
      </section>
      <section className="panel p09-panel">
        <div className="micro-label">03 / RULE CATALOG</div>
        <h2>Quy tắc Java dự kiến</h2>
        {rules.map(rule=>{
          const choice=choices.find(c=>c.ruleCode===rule.code)
          return <div className="p09-rule" key={rule.code}>
            <div><strong>{rule.title}</strong><small>{rule.code} · v{rule.ruleVersion} · {rule.category}</small>
              <p>{rule.description}</p></div>
            <div className="p09-controls">
              <label><input type="checkbox" checked={choice?.enabled??false}
                onChange={e=>edit(rule.code,{enabled:e.target.checked})}/> Bật</label>
              <label>Mức độ
                <select value={choice?.severity??rule.defaultSeverity}
                  onChange={e=>edit(rule.code,{severity:e.target.value})}>
                  {['INFO','LOW','MEDIUM','HIGH','CRITICAL'].map(level=>
                    <option key={level} value={level}>{level}</option>)}
                </select>
              </label>
            </div>
          </div>
        })}
        {rules.length===0&&<p className="p09-muted">Chọn Project để tải danh mục từ PostgreSQL.</p>}
      </section>
    </section>
    <section className="panel p09-panel">
      <div className="micro-label">04 / IMMUTABLE HISTORY</div>
      <h2>Lịch sử phiên bản</h2>
      {selectedProfile?<table className="p09-table"><thead><tr><th>Phiên bản</th><th>Thời điểm</th>
        <th>Quy tắc bật</th></tr></thead><tbody>
        {history.map(item=><tr key={item.id}><td>v{item.version}</td>
          <td>{new Date(item.createdAt).toLocaleString('vi-VN')}</td>
          <td>{item.rules.filter(rule=>rule.enabled).length}/{item.rules.length}</td></tr>)}
      </tbody></table>:<p className="p09-muted">Chọn hồ sơ đã lưu để xem revision.</p>}
    </section>
  </main>
}
