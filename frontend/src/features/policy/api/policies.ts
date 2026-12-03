import { csrfHeader } from '../../../shared/api/csrf'

export type Rule = {
  code:string;title:string;category:string;language:string;
  defaultSeverity:string;description:string;ruleVersion:number
}
export type RuleChoice={ruleCode:string;enabled:boolean;severity:string}
export type Profile={id:string;name:string;currentVersion:number;createdAt:string;rules:RuleChoice[]}
export type Revision={id:string;version:number;createdAt:string;rules:RuleChoice[]}

const base=(org:string,project:string)=>'/api/v1/organizations/'+encodeURIComponent(org)
  +'/projects/'+encodeURIComponent(project)+'/policies'
async function request<T>(url:string,init:RequestInit={}):Promise<T>{
  const response=await fetch(url,{
    credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers},
  })
  if(!response.ok){
    throw new Error(response.status===403?'Không có quyền thao tác chính sách.'
      :response.status===409?'Xung đột phiên bản hoặc tên hồ sơ. Tải lại dữ liệu.'
      :'Policy API HTTP '+response.status)
  }
  return await response.json() as T
}
export const rules=(org:string,project:string,signal?:AbortSignal)=>
  request<Rule[]>(base(org,project)+'/rules',{signal})
export const profiles=(org:string,project:string,signal?:AbortSignal)=>
  request<Profile[]>(base(org,project)+'/profiles',{signal})
export const revisions=(org:string,project:string,id:string,signal?:AbortSignal)=>
  request<Revision[]>(base(org,project)+'/profiles/'+encodeURIComponent(id)+'/revisions',{signal})
export async function create(org:string,project:string,name:string,choices:RuleChoice[]){
  return request<Profile>(base(org,project)+'/profiles',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({name,rules:choices}),
  })
}
export async function update(org:string,project:string,id:string,expectedVersion:number,
                             choices:RuleChoice[]){
  return request<Profile>(base(org,project)+'/profiles/'+encodeURIComponent(id),{
    method:'PUT',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({expectedVersion,rules:choices}),
  })
}
