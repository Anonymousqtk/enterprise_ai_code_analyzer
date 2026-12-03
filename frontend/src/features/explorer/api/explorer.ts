import { csrfHeader } from '../../../shared/api/csrf'

export type IndexedFile = {
  path: string; language: string; byteCount: number; lineCount: number
  symbolCount: number; truncated: boolean
}
export type ImportReference = { filePath: string; kind: 'IMPORT' | 'MANIFEST'; reference: string }
export type IndexedLanguage = { language: string; files: number; lines: number }
export type SourceIndex = {
  snapshotId: string; sha256: string; indexedAt: string
  fileCount: number; lineCount: number; dependencyCount: number
  languages: IndexedLanguage[]; files: IndexedFile[]; dependencies: ImportReference[]
}
export class ExplorerApiError extends Error {
  constructor(readonly status: number) {
    super(status===401?'Bạn chưa đăng nhập.'
      :status===403?'Tài khoản không có quyền đối với Project này.'
      :status===404?'Snapshot chưa được lập chỉ mục.'
      :status===409?'Snapshot không còn hợp lệ hoặc đã thay đổi.'
      :'Explorer API HTTP '+status)
  }
}
const path=(org:string,project:string,id:string)=>'/api/v1/organizations/'
  +encodeURIComponent(org)+'/projects/'+encodeURIComponent(project)
  +'/sources/'+encodeURIComponent(id)+'/explorer'
async function request(url:string,init:RequestInit={}):Promise<SourceIndex>{
  const response=await fetch(url,{
    credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers},
  })
  if(!response.ok)throw new ExplorerApiError(response.status)
  return (await response.json()) as SourceIndex
}
export const readIndex=(org:string,project:string,id:string,signal?:AbortSignal)=>
  request(path(org,project,id),{signal})
export const buildIndex=async(org:string,project:string,id:string)=>
  request(path(org,project,id),{method:'POST',headers:await csrfHeader()})
