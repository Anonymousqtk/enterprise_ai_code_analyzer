import { csrfHeader } from '../../../shared/api/csrf'

export type JavaRun = {
  id:string;snapshotId:string;policyProfileId:string;policyVersion:number;
  sourceSha256:string;analyzerVersion:string;status:'COMPLETE'|'PARTIAL';
  javaFiles:number;scannedFiles:number;skippedFiles:number;findingCount:number;createdAt:string
}
export type JavaFinding={
  id:string;ruleCode:string;ruleVersion:number;severity:string;path:string;
  lineNumber:number;description:string;evidenceKind:string;confidence:string
}
export type JavaCoverage = {
  runId:string;verification:'VERIFIED_LIMITED'|'INCOMPLETE'|'UNVERIFIED'
  totalSnapshotFiles:number;nonJavaFiles:number;
  expectedJavaFiles:number;scannedFiles:number;skippedFiles:number;
  enabledRules:number;executedRules:number;unsupportedRules:number;
  files:{path:string;status:string}[];
  rules:{ruleCode:string;ruleVersion:number;status:string}[];
  limitations:string[]
}
export type EngineStatus='IMPLEMENTED_LIMITED'|'EXPERIMENTAL_OPT_IN'|'NOT_INTEGRATED'|'FUTURE_PHASE'
export type EngineCapability={
  id:string;name:string;phase:string;status:EngineStatus;input:string;
  requiresBuild:boolean|null;domains:string[];rules:string[];limitation:string
}
export type JavaEngineCapabilities={
  schemaVersion:number;scanReadiness:string;honestyContract:string;
  engines:EngineCapability[];
  standards:{id:string;type:string;status:string}[]
}
const base=(org:string,project:string)=>'/api/v1/organizations/'+encodeURIComponent(org)
  +'/projects/'+encodeURIComponent(project)+'/java-analysis'
async function request<T>(url:string,init:RequestInit={}):Promise<T>{
  const response=await fetch(url,{credentials:'same-origin',cache:'no-store',...init,
    headers:{Accept:'application/json',...init.headers}})
  if(!response.ok)throw new Error(response.status===403?'Không có quyền Java analysis.'
    :response.status===404?'Snapshot P07 hoặc policy revision không thuộc Project này.'
    :response.status===409?'Snapshot không còn hợp lệ hoặc checksum không khớp.'
    :response.status===429?'Hệ thống đang xử lý quá nhiều lượt phân tích.'
    :'Java analysis API HTTP '+response.status)
  return await response.json() as T
}
export const capabilities=(org:string,project:string,signal?:AbortSignal)=>
  request<JavaEngineCapabilities>(base(org,project)+'/capabilities',{signal})
export const runs=(org:string,project:string,signal?:AbortSignal)=>
  request<JavaRun[]>(base(org,project)+'/runs',{signal})
export const findings=(org:string,project:string,id:string,signal?:AbortSignal)=>
  request<JavaFinding[]>(base(org,project)+'/runs/'+encodeURIComponent(id)+'/findings',{signal})
export const coverage=(org:string,project:string,id:string,signal?:AbortSignal)=>
  request<JavaCoverage>(base(org,project)+'/runs/'+encodeURIComponent(id)+'/coverage',{signal})
export async function start(org:string,project:string,snapshotId:string,
                            policyProfileId:string,policyVersion:number){
  return request<JavaRun>(base(org,project)+'/runs',{method:'POST',
    headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({snapshotId,policyProfileId,policyVersion})})
}

export type PmdConfig={enabled:boolean;ready:boolean;reasonCode:string;
  nextStep:string;mode:string;limitation:string}
export type PmdRun={
  id:string;snapshotId:string;snapshotSha256:string;
  status:'SUCCEEDED'|'FAILED'|'TIMED_OUT';engineVersion:string;engineImage:string;
  javaFiles:number;examinedFiles:number;findingCount:number;
  errorReason:string|null;createdAt:string
}
export type PmdFinding={
  id:string;ruleCode:string;path:string;lineNumber:number;
  priority:number;description:string;evidenceKind:string
}
export const pmdConfig=(org:string,project:string,signal?:AbortSignal)=>
  request<PmdConfig>(base(org,project)+'/pmd/config',{signal})
export const pmdRuns=(org:string,project:string,signal?:AbortSignal)=>
  request<PmdRun[]>(base(org,project)+'/pmd/runs',{signal})
export const pmdFindings=(org:string,project:string,id:string,signal?:AbortSignal)=>
  request<PmdFinding[]>(base(org,project)+'/pmd/runs/'+encodeURIComponent(id)+'/findings',{signal})
export async function startPmd(org:string,project:string,snapshotId:string){
  return request<PmdRun>(base(org,project)+'/pmd/runs',{method:'POST',
    headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({snapshotId})})
}

export type SourceEngineId='checkstyle'|'semgrep'
export type SourceEngineConfig={
  enabled:boolean;ready:boolean;reasonCode:string;nextStep:string;limitation:string
}
export type SourceEngineRun={
  id:string;snapshotId:string;snapshotSha256:string;engineId:SourceEngineId;
  engineVersion:string;status:'SUCCEEDED'|'FAILED'|'TIMED_OUT';
  javaFiles:number;evidenceFiles:number;findingCount:number;
  failureReason:string|null;createdAt:string
}
export type SourceEngineFinding={
  id:string;ruleCode:string;path:string;lineNumber:number;priority:number;
  description:string;evidenceKind:string
}
const sourceEngine=(org:string,project:string,engine:SourceEngineId)=>
  base(org,project)+'/source-engines/'+engine
export const sourceEngineConfig=(org:string,project:string,engine:SourceEngineId,signal?:AbortSignal)=>
  request<SourceEngineConfig>(sourceEngine(org,project,engine)+'/config',{signal})
export const sourceEngineRuns=(org:string,project:string,engine:SourceEngineId,signal?:AbortSignal)=>
  request<SourceEngineRun[]>(sourceEngine(org,project,engine)+'/runs',{signal})
export const sourceEngineFindings=(org:string,project:string,engine:SourceEngineId,
  runId:string,signal?:AbortSignal)=>
  request<SourceEngineFinding[]>(sourceEngine(org,project,engine)+'/runs/'+
    encodeURIComponent(runId)+'/findings',{signal})
export async function startSourceEngine(org:string,project:string,
  engine:SourceEngineId,snapshotId:string){
  return request<SourceEngineRun>(sourceEngine(org,project,engine)+'/runs',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({snapshotId})})
}

export type FindingSourceContext={
  path:string;lineNumber:number;startLine:number;endLine:number;
  code:string;redacted:boolean;snapshotSha256:string
}
export const findingSourceContext=(org:string,project:string,engine:string,
  runId:string,findingId:string,signal?:AbortSignal)=>{
  const query=new URLSearchParams({engine,runId,findingId})
  return request<FindingSourceContext>(base(org,project)+'/remediation/source-context?'+
    query.toString(),{signal})
}

export type ExternalEngineId='sonarqube'|'dependency-check'
export type ExternalEngineConfig={ready:boolean;reason:string;limitation:string}
export type ExternalEngineRun={
  id:string;snapshotId:string;engineId:ExternalEngineId;
  status:'EXTERNAL_UNVERIFIED'|'SUCCEEDED_LIMITED'|'BLOCKED'|'FAILED'|'TIMED_OUT';
  findingCount:number;createdAt:string;artifactCount:number;failureReason:string|null
}
export type ExternalEngineFinding={rule:string;path:string;severity:string;kind:string}
const externalEngine=(org:string,project:string,engine:ExternalEngineId)=>
  base(org,project)+'/external-engines/'+engine
export const externalEngineConfig=(org:string,project:string,engine:ExternalEngineId,signal?:AbortSignal)=>
  request<ExternalEngineConfig>(externalEngine(org,project,engine)+'/config',{signal})
export const externalEngineRuns=(org:string,project:string,engine:ExternalEngineId,signal?:AbortSignal)=>
  request<ExternalEngineRun[]>(externalEngine(org,project,engine)+'/runs',{signal})
export const externalEngineFindings=(org:string,project:string,engine:ExternalEngineId,
  runId:string,signal?:AbortSignal)=>
  request<ExternalEngineFinding[]>(externalEngine(org,project,engine)+'/runs/'+
    encodeURIComponent(runId)+'/findings',{signal})
export async function syncSonarQube(org:string,project:string,snapshotId:string){
  return request<ExternalEngineRun>(externalEngine(org,project,'sonarqube')+'/sync',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({snapshotId})})
}
export async function importDependencyCheck(org:string,project:string,snapshotId:string,
  report:string){
  return request<ExternalEngineRun>(externalEngine(org,project,'dependency-check')+
    '/imports?snapshotId='+encodeURIComponent(snapshotId),{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},body:report})
}

export async function runDependencyCheck(org:string,project:string,snapshotId:string){
  return request<ExternalEngineRun>(externalEngine(org,project,'dependency-check')+'/runs',{
    method:'POST',headers:{'Content-Type':'application/json',...await csrfHeader()},
    body:JSON.stringify({snapshotId})})
}
