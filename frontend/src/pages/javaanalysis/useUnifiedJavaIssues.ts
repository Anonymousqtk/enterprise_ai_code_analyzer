import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { JavaFinding,JavaRun, PmdFinding,SourceEngineFinding,
  SourceEngineId,SourceEngineRun,PmdRun } from '../../features/javaanalysis/api/javaAnalysis'

export type IssueEngine='AST'|'PMD'|'Checkstyle'|'Semgrep'
export type IssueCategory='security'|'reliability'|'maintainability'|'style'
export type ScanIssue={
  id:string;findingId:string;engine:IssueEngine;runId:string;snapshotId:string;
  ruleCode:string;path:string;lineNumber:number;severity:string;category:IssueCategory;
  description:string;confidence:string;createdAt:string
}
export type EngineScanStatus={
  engine:IssueEngine;status:string;time?:string;message?:string
}
const severityFromPriority=(priority:number,engine:IssueEngine)=>
  engine==='Checkstyle'?'LOW':
  engine==='PMD'?(priority<=1?'HIGH':priority<=3?'MEDIUM':'LOW'):
  priority<=2?'HIGH':priority===3?'MEDIUM':'LOW'
const categoryFor=(engine:IssueEngine,rule:string):IssueCategory=>{
  const r=rule.toLowerCase()
  if(engine==='Checkstyle'||r.includes('unusedimport'))return 'style'
  if(engine==='Semgrep'||r.includes('sql')||r.includes('secret')||
      r.includes('injection')||r.includes('crypto')||r.includes('exec'))return 'security'
  if(r.includes('resource')||r.includes('exception')||r.includes('null')||
      r.includes('close')||r.includes('catch'))return 'reliability'
  return 'maintainability'
}
const fromPmd=(rows:PmdFinding[],run:PmdRun):ScanIssue[]=>
  rows.map(item=>({id:'PMD:'+run.id+':'+item.id,findingId:item.id,
    engine:'PMD',runId:run.id,snapshotId:run.snapshotId,ruleCode:item.ruleCode,
    path:item.path,lineNumber:item.lineNumber,severity:severityFromPriority(item.priority,'PMD'),
    category:categoryFor('PMD',item.ruleCode),
    description:item.description,confidence:'NEEDS_REVIEW',createdAt:run.createdAt}))
const fromSource=(rows:SourceEngineFinding[],run:SourceEngineRun):ScanIssue[]=>
  rows.map(item=>({id:run.engineId+':'+run.id+':'+item.id,findingId:item.id,
    engine:run.engineId==='checkstyle'?'Checkstyle':'Semgrep',
    runId:run.id,snapshotId:run.snapshotId,ruleCode:item.ruleCode,
    path:item.path,lineNumber:item.lineNumber,
    severity:severityFromPriority(item.priority,run.engineId==='checkstyle'?'Checkstyle':'Semgrep'),
    category:categoryFor(run.engineId==='checkstyle'?'Checkstyle':'Semgrep',item.ruleCode),description:item.description,
    confidence:'NEEDS_REVIEW',createdAt:run.createdAt}))
const lastFor=(runs:{snapshotId:string;createdAt:string}[],snapshot:string)=>
  runs.filter(run=>run.snapshotId===snapshot)
    .sort((a,b)=>b.createdAt.localeCompare(a.createdAt))[0]

/** One latest actual run per engine and snapshot; never mix runs from different source revisions. */
export function useUnifiedJavaIssues(org:string,project:string,snapshot:string,
  run:JavaRun|undefined,ast:JavaFinding[],refresh:number){
  const [extra,setExtra]=useState<ScanIssue[]>([])
  const [status,setStatus]=useState<EngineScanStatus[]>([])
  const [loading,setLoading]=useState(false)
  const [warning,setWarning]=useState('')
  useEffect(()=>{
    const controller=new AbortController()
    setExtra([]);setStatus([]);setWarning('')
    if(!isUuid(org)||!isUuid(project)||!isUuid(snapshot)){setLoading(false);return}
    setLoading(true)
    async function load(){
      const reports=await Promise.allSettled([
        api.pmdRuns(org,project,controller.signal),
        api.sourceEngineRuns(org,project,'checkstyle',controller.signal),
        api.sourceEngineRuns(org,project,'semgrep',controller.signal)
      ])
      if(controller.signal.aborted)return
      const names:IssueEngine[]=['PMD','Checkstyle','Semgrep']
      const tasks:Promise<ScanIssue[]>[]=[]
      const statuses:EngineScanStatus[]=[]
      let problems=0
      reports.forEach((result,i)=>{
        const engine=names[i]
        if(result.status==='rejected'){
          problems++
          statuses.push({engine,status:'UNKNOWN',message:'Không lấy được lịch sử engine'})
          return
        }
        const selected=lastFor(result.value,snapshot) as PmdRun|SourceEngineRun|undefined
        if(!selected){
          statuses.push({engine,status:'NOT_RUN',message:'Chưa có lượt quét cho snapshot'})
          return
        }
        if(run&&selected.snapshotSha256!==run.sourceSha256){
          statuses.push({engine,status:'HASH_MISMATCH',time:selected.createdAt,
            message:'Snapshot SHA không khớp với lượt AST đã chọn'})
          problems++
          return
        }
        statuses.push({engine,status:selected.status,time:selected.createdAt,
          message:selected.status==='SUCCEEDED'?'Dữ liệu từ lượt quét mới nhất của engine':
            'Lượt quét gần nhất không thành công'})
        if(selected.status!=='SUCCEEDED')return
        if(engine==='PMD')
          tasks.push(api.pmdFindings(org,project,selected.id,controller.signal)
            .then(rows=>fromPmd(rows,selected as PmdRun)))
        else
          tasks.push(api.sourceEngineFindings(org,project,
            engine==='Checkstyle'?'checkstyle':'semgrep' as SourceEngineId,
            selected.id,controller.signal).then(rows=>
              fromSource(rows,selected as SourceEngineRun)))
      })
      const rows=await Promise.allSettled(tasks)
      if(controller.signal.aborted)return
      setExtra(rows.flatMap(result=>result.status==='fulfilled'?result.value:[]))
      if(rows.some(result=>result.status==='rejected'))problems++
      setStatus(statuses)
      if(problems>0)setWarning('Một số báo cáo engine chưa tải được hoặc không khớp snapshot. Không kết luận đã quét đủ.')
    }
    load().catch(error=>{
      if(!controller.signal.aborted)setWarning(error instanceof Error?error.message:'Không tải được kết quả engine.')
    }).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project,snapshot,run?.id,run?.sourceSha256,refresh])
  const primary:ScanIssue[]=run?.snapshotId===snapshot?ast.map(item=>({
    id:'AST:'+run.id+':'+item.id,findingId:item.id,engine:'AST',runId:run.id,
    snapshotId:run.snapshotId,ruleCode:item.ruleCode,path:item.path,
    lineNumber:item.lineNumber,severity:item.severity,
    category:categoryFor('AST',item.ruleCode),description:item.description,
    confidence:item.confidence,createdAt:run.createdAt
  })):[]
  return {issues:[...primary,...extra],status,loading,warning}
}
