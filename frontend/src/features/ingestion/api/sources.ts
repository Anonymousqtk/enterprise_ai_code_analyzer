import { csrfHeader } from '../../../shared/api/csrf'

export type SourceKind = 'FILE' | 'ZIP' | 'SNIPPET' | 'GITHUB'
export type SourceSnapshot = {
  id: string; projectId: string; kind: SourceKind; displayName: string
  provenance: string | null; sha256: string; byteCount: number
  entryCount: number; state: 'QUARANTINED'; createdAt: string
}
export type GitHubReference = { owner: string; repository: string; commitSha: string }

export class SourceApiError extends Error {
  constructor(readonly status: number, detail?: string) {
    super(status===401?'Chưa đăng nhập Keycloak.'
      :status===403?'Không có quyền source:import hoặc project:read cho dự án này.'
      :status===413?'Mã nguồn vượt quá giới hạn 20 MiB.'
       :status===400?detail ? 'Đầu vào bị từ chối: ' + detail : 'Đầu vào không hợp lệ (tên tệp, ZIP hoặc commit SHA).'
      :status===502?'Không tải được kho GitHub công khai.'
      :'API trả mã HTTP '+status)
  }
}
function base(org:string, project:string) {
  return '/api/v1/organizations/'+encodeURIComponent(org)+'/projects/'
    +encodeURIComponent(project)+'/sources'
}
async function request<T>(url:string,init:RequestInit={}):Promise<T> {
  const response=await fetch(url,{
    credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers},
  })
  if(!response.ok) {
    let detail: string | undefined
    if(response.status===400) {
      const payload: unknown=await response.json().catch(()=>null)
      if(payload && typeof payload==='object' && 'detail' in payload) {
        const value=(payload as {detail?: unknown}).detail
        if(typeof value==='string' && value.length<=240) detail=value
      }
    }
    throw new SourceApiError(response.status,detail)
  }
  return (await response.json()) as T
}
export const snapshots=(org:string,project:string,signal?:AbortSignal)=>
  request<SourceSnapshot[]>(base(org,project),{signal})

export async function upload(org:string,project:string,file:File) {
  const form=new FormData()
  form.set('file',file)
  return request<SourceSnapshot>(base(org,project)+'/upload',{
    method:'POST',headers:await csrfHeader(),body:form,
  })
}
export async function snippet(org:string,project:string,name:string,code:string) {
  return request<SourceSnapshot>(base(org,project)+'/snippet',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({name,code}),
  })
}
export async function github(org:string,project:string,ref:GitHubReference) {
  return request<SourceSnapshot>(base(org,project)+'/github',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify(ref),
  })
}
