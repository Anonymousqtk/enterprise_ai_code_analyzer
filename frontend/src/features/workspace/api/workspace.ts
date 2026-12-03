import { csrfHeader } from '../../../shared/api/csrf'

export type Organization = { id: string; name: string; version: number }
export type Project = {
  id: string; organizationId: string; name: string
  description: string | null; version: number
}
export type ProjectInput = { name: string; description: string }
export class WorkspaceError extends Error {
  constructor(readonly status: number) {
    super(status===401?'Bạn chưa đăng nhập.'
      :status===403?'Tài khoản không có quyền trong tổ chức này.'
      :status===409?'Dữ liệu đã thay đổi; hãy tải lại trước khi sửa.'
      :status===404?'Không tìm thấy tổ chức hoặc dự án.'
      :'API trả HTTP '+status)
  }
}
async function request<T>(path: string,init: RequestInit = {}): Promise<T> {
  const response=await fetch(path,{
    credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers},
  })
  if(!response.ok) throw new WorkspaceError(response.status)
  if(response.status===204) return undefined as T
  return (await response.json()) as T
}
async function mutation<T>(path:string,method:string,body?:object):Promise<T> {
  const csrf=await csrfHeader()
  return request<T>(path,{method,headers:{...csrf,'Content-Type':'application/json'},
    ...(body?{body:JSON.stringify(body)}:{})})
}
const orgPath=(id:string)=>'/api/v1/organizations/'+encodeURIComponent(id)
const projectPath=(org:string)=>orgPath(org)+'/projects'
export const organizations=(signal?:AbortSignal)=>
  request<Organization[]>('/api/v1/organizations',{signal})
export const organization=(org:string,signal?:AbortSignal)=>
  request<Organization>(orgPath(org),{signal})
export const projects=(org:string,signal?:AbortSignal)=>
  request<Project[]>(projectPath(org),{signal})
export const project=(org:string,id:string,signal?:AbortSignal)=>
  request<Project>(projectPath(org)+'/'+encodeURIComponent(id),{signal})
export const renameOrganization=(org:string,name:string,expectedVersion:number)=>
  mutation<void>(orgPath(org),'PUT',{name,expectedVersion})
export const createProject=(org:string,input:ProjectInput)=>
  mutation<{id:string}>(projectPath(org),'POST',input)
export const updateProject=(org:string,item:Project,input:ProjectInput)=>
  mutation<void>(projectPath(org)+'/'+encodeURIComponent(item.id),'PUT',
    {...input,expectedVersion:item.version})
export async function deactivateProject(org:string,item:Project) {
  const csrf=await csrfHeader()
  await request<void>(projectPath(org)+'/'+encodeURIComponent(item.id)
    +'?expectedVersion='+item.version,{method:'DELETE',headers:csrf})
}
