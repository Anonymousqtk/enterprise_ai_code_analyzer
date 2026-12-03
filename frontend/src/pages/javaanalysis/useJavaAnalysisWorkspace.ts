import { useEffect, useState } from 'react'
import { organizations, projects, type Organization, type Project } from '../../features/workspace/api/workspace'
import { snapshots, type SourceSnapshot } from '../../features/ingestion/api/sources'
import { profiles, type Profile } from '../../features/policy/api/policies'
import { readIndex, type SourceIndex, ExplorerApiError } from '../../features/explorer/api/explorer'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { JavaRun, JavaFinding, JavaCoverage } from '../../features/javaanalysis/api/javaAnalysis'

const describe = (error:unknown) => error instanceof Error ? error.message : 'Không tải được dữ liệu.'

export function useJavaAnalysisWorkspace() {
  const [orgs,setOrgs] = useState<Organization[]>([])
  const [projectList,setProjectList] = useState<Project[]>([])
  const [sources,setSources] = useState<SourceSnapshot[]>([])
  const [profileList,setProfiles] = useState<Profile[]>([])
  const [org,setOrg] = useState('')
  const [project,setProject] = useState('')
  const [snapshot,setSnapshot] = useState('')
  const [profile,setProfile] = useState('')
  const [index,setIndex] = useState<SourceIndex|null>(null)
  const [history,setHistory] = useState<JavaRun[]>([])
  const [selectedRun,setSelectedRun] = useState('')
  const [coverage,setCoverage] = useState<JavaCoverage|null>(null)
  const [findings,setFindings] = useState<JavaFinding[]>([])
  const [loading,setLoading] = useState(false)
  const [indexLoading,setIndexLoading] = useState(false)
  const [evidenceLoading,setEvidenceLoading] = useState(false)
  const [running,setRunning] = useState(false)
  const [error,setError] = useState('')
  const [notice,setNotice] = useState('')
  const [refresh,setRefresh] = useState(0)
  const [orgRefresh,setOrgRefresh] = useState(0)

  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(items=>{
      if(controller.signal.aborted)return
      setOrgs(items)
      setOrg(current=>items.some(item=>item.id===current)?current:current||items[0]?.id||'')
    }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được tổ chức: '+describe(err))})
    return ()=>controller.abort()
  },[orgRefresh])

  useEffect(()=>{
    const controller=new AbortController()
    setProjectList([])
    setProject('')
    if(!isUuid(org))return
    projects(org,controller.signal).then(items=>{
      if(controller.signal.aborted)return
      setProjectList(items)
      setProject(current=>items.some(item=>item.id===current)?current:items[0]?.id||'')
    }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được dự án: '+describe(err))})
    return ()=>controller.abort()
  },[org])

  useEffect(()=>{
    const controller=new AbortController()
    setSources([]);setProfiles([]);setHistory([])
    setSnapshot('');setProfile('');setSelectedRun('');setCoverage(null);setFindings([])
    if(!isUuid(org)||!isUuid(project))return
    setLoading(true)
    Promise.all([snapshots(org,project,controller.signal),
      profiles(org,project,controller.signal),api.runs(org,project,controller.signal)])
      .then(([files,policies,runs])=>{
        if(controller.signal.aborted)return
        setSources(files);setProfiles(policies);setHistory(runs)
        setSnapshot(current=>files.some(item=>item.id===current)?current:files[0]?.id||'')
        setProfile(current=>policies.some(item=>item.id===current)?current:policies[0]?.id||'')
        setSelectedRun(current=>runs.some(item=>item.id===current)?current:runs[0]?.id||'')
        setError('')
      }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được dữ liệu dự án: '+describe(err))})
      .finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project,refresh])

  useEffect(()=>{
    const controller=new AbortController()
    setIndex(null)
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot))return
    setIndexLoading(true)
    readIndex(org,project,snapshot,controller.signal).then(value=>{
      if(!controller.signal.aborted)setIndex(value)
    }).catch(err=>{
      if(!controller.signal.aborted && !(err instanceof ExplorerApiError && err.status===404))
        setError('Không đọc được chỉ mục P07: '+describe(err))
    }).finally(()=>{if(!controller.signal.aborted)setIndexLoading(false)})
    return ()=>controller.abort()
  },[org,project,snapshot,refresh])

  useEffect(()=>{
    const controller=new AbortController()
    setCoverage(null);setFindings([])
    if(!isUuid(org)||!isUuid(project)||!isUuid(selectedRun))return
    setEvidenceLoading(true)
    Promise.all([api.coverage(org,project,selectedRun,controller.signal),
      api.findings(org,project,selectedRun,controller.signal)])
      .then(([details,issues])=>{
        if(!controller.signal.aborted){setCoverage(details);setFindings(issues)}
      }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được bằng chứng phân tích: '+describe(err))})
      .finally(()=>{if(!controller.signal.aborted)setEvidenceLoading(false)})
    return ()=>controller.abort()
  },[org,project,selectedRun,refresh])

  useEffect(()=>{
    if(!snapshot){setSelectedRun('');return}
    setSelectedRun(current=>{
      const chosen=history.find(item=>item.id===current)
      if(chosen?.snapshotId===snapshot)return current
      return history.find(item=>item.snapshotId===snapshot)?.id||''
    })
  },[snapshot,history])

  async function execute(){
    const chosen=profileList.find(item=>item.id===profile)
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot)||!chosen){
      setError('Chọn tổ chức, dự án, snapshot và chính sách trước khi chạy.');return
    }
    if(!index){setError('Snapshot chưa được lập chỉ mục. Mở Source Explorer (P07) trước.');return}
    setRunning(true);setError('');setNotice('')
    try{
      const run=await api.start(org,project,snapshot,profile,chosen.currentVersion)
      setSelectedRun(run.id)
      setNotice('Đã ghi nhận lượt phân tích. Xem mục Kết quả và Việc cần làm để xác minh mức độ bao phủ.')
      setRefresh(value=>value+1)
    }catch(err){setError('Không thể chạy Java Analysis: '+describe(err))}
    finally{setRunning(false)}
  }

  function chooseRun(id:string){
    const run=history.find(item=>item.id===id)
    if(!run)return
    setSnapshot(run.snapshotId)
    setProfile(run.policyProfileId)
    setSelectedRun(run.id)
  }
  const selectedProfile=profileList.find(item=>item.id===profile)
  const selectedSource=sources.find(item=>item.id===snapshot)
  const selectedProject=projectList.find(item=>item.id===project)
  const selectedOrg=orgs.find(item=>item.id===org)
  const currentRun=history.find(item=>item.id===selectedRun&&item.snapshotId===snapshot)
  return {orgs,projectList,sources,profileList,org,project,snapshot,profile,index,
    selectedProfile,selectedSource,selectedProject,selectedOrg,
    history,selectedRun,currentRun,coverage,findings,loading,indexLoading,evidenceLoading,running,
    error,notice,setOrg,setProject,setSnapshot,setProfile,setSelectedRun,
    setError,setNotice,execute,chooseRun,reload:()=>setRefresh(v=>v+1),
    reloadOrganizations:()=>{setError('');setOrgRefresh(v=>v+1)}}
}
