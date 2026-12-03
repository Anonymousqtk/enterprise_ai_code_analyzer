import { useEffect,useState, type Dispatch,type SetStateAction } from 'react'
import { organizations,projects,type Organization,type Project } from '../../features/workspace/api/workspace'
import { isUuid } from '../../features/iam/api/iam'

const detail=(error:unknown)=>error instanceof Error?error.message:'Không tải được dữ liệu.'
export function useJavaWorkspaceScope(setError:Dispatch<SetStateAction<string>>){
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectList,setProjectList]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [orgRefresh,setOrgRefresh]=useState(0)
  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(items=>{
      if(controller.signal.aborted)return
      setOrgs(items)
      setOrg(current=>items.some(item=>item.id===current)?current:current||items[0]?.id||'')
    }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được tổ chức: '+detail(err))})
    return ()=>controller.abort()
  },[orgRefresh,setError])
  useEffect(()=>{
    const controller=new AbortController()
    setProjectList([]);setProject('')
    if(!isUuid(org))return
    projects(org,controller.signal).then(items=>{
      if(controller.signal.aborted)return
      setProjectList(items)
      setProject(current=>items.some(item=>item.id===current)?current:items[0]?.id||'')
    }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được dự án: '+detail(err))})
    return ()=>controller.abort()
  },[org,setError])
  return {orgs,projectList,org,project,setOrg,setProject,
    reloadOrganizations:()=>{setError('');setOrgRefresh(v=>v+1)}}
}
