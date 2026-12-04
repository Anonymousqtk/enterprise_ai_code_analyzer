import { useEffect,useState } from 'react'
import { snapshots,type SourceSnapshot } from '../../features/ingestion/api/sources'
import { profiles,type Profile } from '../../features/policy/api/policies'
import { readIndex,type SourceIndex,ExplorerApiError } from '../../features/explorer/api/explorer'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { useJavaWorkspaceScope } from './useJavaWorkspaceScope'
import { useJavaEvidence } from './useJavaEvidence'

const detail=(error:unknown)=>error instanceof Error?error.message:'Không tải được dữ liệu.'
export function useJavaAnalysisWorkspace(){
  const [error,setError]=useState('')
  const scope=useJavaWorkspaceScope(setError)
  const {org,project,orgs,projectList}=scope
  const [sources,setSources]=useState<SourceSnapshot[]>([])
  const [profileList,setProfiles]=useState<Profile[]>([])
  const [snapshot,setSnapshot]=useState('')
  const [profile,setProfile]=useState('')
  const [index,setIndex]=useState<SourceIndex|null>(null)
  const [history,setHistory]=useState<JavaRun[]>([])
  const [selectedRun,setSelectedRun]=useState('')
  const [loading,setLoading]=useState(false)
  const [indexLoading,setIndexLoading]=useState(false)
  const [running,setRunning]=useState(false)
  const [notice,setNotice]=useState('')
  const [refresh,setRefresh]=useState(0)
  const {coverage,findings,evidenceLoading}=
    useJavaEvidence(org,project,selectedRun,refresh,setError)

  useEffect(()=>{
    setSources([]);setProfiles([]);setHistory([])
    setSnapshot('');setProfile('');setSelectedRun('')
  },[org,project])

  useEffect(()=>{
    const controller=new AbortController()
    if(!isUuid(org)||!isUuid(project)){setLoading(false);return}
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
      }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được dữ liệu dự án: '+detail(err))})
      .finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project,refresh])

  useEffect(()=>{
    const controller=new AbortController()
    setIndex(null)
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot)){
      setIndexLoading(false);return
    }
    setIndexLoading(true)
    readIndex(org,project,snapshot,controller.signal).then(value=>{
      if(!controller.signal.aborted)setIndex(value)
    }).catch(err=>{
      if(!controller.signal.aborted&&!(err instanceof ExplorerApiError&&err.status===404))
        setError('Không đọc được chỉ mục P07: '+detail(err))
    }).finally(()=>{if(!controller.signal.aborted)setIndexLoading(false)})
    return ()=>controller.abort()
  },[org,project,snapshot,refresh])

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
      setError('Chọn tổ chức, dự án, snapshot và chính sách trước khi chạy.');return null
    }
    if(!index||index.snapshotId!==snapshot){
      setError('Snapshot chưa được lập chỉ mục. Mở Source Explorer (P07) trước.');return null
    }
    setRunning(true);setError('');setNotice('')
    try{
      const run=await api.start(org,project,snapshot,profile,chosen.currentVersion)
      setSelectedRun(run.id)
      setNotice('Đã ghi nhận lượt phân tích. Xem mục Kết quả và Việc cần làm để xác minh mức độ bao phủ.')
      setRefresh(value=>value+1)
      return run
    }catch(err){setError('Không thể chạy Java Analysis: '+detail(err));return null}
    finally{setRunning(false)}
  }
  function chooseRun(id:string){
    const run=history.find(item=>item.id===id)
    if(!run)return
    setSnapshot(run.snapshotId);setProfile(run.policyProfileId);setSelectedRun(run.id)
  }
  const selectedProfile=profileList.find(item=>item.id===profile)
  const selectedSource=sources.find(item=>item.id===snapshot)
  const selectedProject=projectList.find(item=>item.id===project)
  const selectedOrg=orgs.find(item=>item.id===org)
  const currentRun=history.find(item=>item.id===selectedRun&&item.snapshotId===snapshot)
  return {...scope,sources,profileList,snapshot,profile,index,
    selectedProfile,selectedSource,selectedProject,selectedOrg,
    history,selectedRun,currentRun,coverage,findings,reloadCount:refresh,loading,indexLoading,evidenceLoading,running,
    error,notice,setSnapshot,setProfile,setSelectedRun,setError,setNotice,execute,chooseRun,
    reload:()=>setRefresh(v=>v+1)}
}
