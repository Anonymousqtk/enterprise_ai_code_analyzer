import { csrfHeader } from '../../../shared/api/csrf'

export type Plugin={
  id:string;version:string;displayName:string;capability:string
  coverageLanguage:string;trustState:string;enabled:boolean
}
export type SandboxStatus={
  enabled:boolean;imagePinned:boolean;runtime:string
  networkPolicy:string;inputPolicy:string
}
export type PluginRun={
  id:string;snapshotId:string;pluginId:string;pluginVersion:string
  indexedSha256:string;status:'PASS'|'FAILED'|'BLOCKED';reason:string
  inputFiles:number;inputLines:number;durationMs:number;createdAt:string
}
export class PluginApiError extends Error{
  constructor(readonly status:number){
    super(status===401?'Bạn chưa đăng nhập.'
      :status===403?'Không có quyền truy cập hoặc chạy plugin trong Project này.'
      :status===404?'Plugin không được phê duyệt.'
      :status===409?'Snapshot chưa lập chỉ mục P07. Mở Source Explorer trước.'
      :status===429?'Sandbox đang đạt giới hạn chạy đồng thời.'
      :'Plugin API HTTP '+status)
  }
}
const scope=(org:string,project:string)=>'/api/v1/organizations/'
  +encodeURIComponent(org)+'/projects/'+encodeURIComponent(project)+'/plugins'
async function json<T>(url:string,init:RequestInit={}):Promise<T>{
  const response=await fetch(url,{
    credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers},
  })
  if(!response.ok)throw new PluginApiError(response.status)
  return (await response.json()) as T
}
export const registry=(org:string,project:string,signal?:AbortSignal)=>
  json<Plugin[]>(scope(org,project),{signal})
export const sandbox=(org:string,project:string,signal?:AbortSignal)=>
  json<SandboxStatus>(scope(org,project)+'/sandbox',{signal})
export const runs=(org:string,project:string,signal?:AbortSignal)=>
  json<PluginRun[]>(scope(org,project)+'/runs',{signal})
export async function run(org:string,project:string,pluginId:string,snapshotId:string){
  return json<PluginRun>(scope(org,project)+'/'+encodeURIComponent(pluginId)
    +'/runs/'+encodeURIComponent(snapshotId),{
    method:'POST',headers:await csrfHeader(),
  })
}
