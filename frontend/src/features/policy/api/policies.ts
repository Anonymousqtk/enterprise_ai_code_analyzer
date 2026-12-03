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
    const problem:unknown=await response.json().catch(()=>null)
    const detail=problem&&typeof problem==='object'&&'detail' in problem
      &&typeof problem.detail==='string'&&problem.detail.length<=300?problem.detail:null
    const reason=response.status===400?'Dữ liệu policy không hợp lệ. '+(detail||'Kiểm tra tên và cấu hình các quy tắc.')
      :response.status===401?'Bạn chưa đăng nhập hoặc phiên đăng nhập đã hết hạn.'
      :response.status===403?'Tài khoản không có quyền quản lý chính sách.'
      :response.status===409?'Tên policy đã tồn tại hoặc phiên bản bị xung đột. Chọn tên khác hoặc tải lại.'
      :'Policy API HTTP '+response.status+(detail?' · '+detail:'')
    throw new Error(reason)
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
