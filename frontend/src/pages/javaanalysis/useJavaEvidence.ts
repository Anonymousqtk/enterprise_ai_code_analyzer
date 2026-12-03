import { useEffect,useState, type Dispatch,type SetStateAction } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { JavaCoverage,JavaFinding } from '../../features/javaanalysis/api/javaAnalysis'

export function useJavaEvidence(org:string,project:string,selectedRun:string,refresh:number,
                                setError:Dispatch<SetStateAction<string>>){
  const [coverage,setCoverage]=useState<JavaCoverage|null>(null)
  const [findings,setFindings]=useState<JavaFinding[]>([])
  const [evidenceLoading,setEvidenceLoading]=useState(false)
  useEffect(()=>{
    const controller=new AbortController()
    setCoverage(null);setFindings([])
    if(!isUuid(org)||!isUuid(project)||!isUuid(selectedRun)){
      setEvidenceLoading(false);return
    }
    setEvidenceLoading(true)
    Promise.all([api.coverage(org,project,selectedRun,controller.signal),
      api.findings(org,project,selectedRun,controller.signal)])
      .then(([details,issues])=>{
        if(!controller.signal.aborted){setCoverage(details);setFindings(issues)}
      }).catch(err=>{if(!controller.signal.aborted)setError('Không tải được bằng chứng phân tích: '+
        (err instanceof Error?err.message:'Lỗi API'))})
      .finally(()=>{if(!controller.signal.aborted)setEvidenceLoading(false)})
    return ()=>controller.abort()
  },[org,project,selectedRun,refresh,setError])
  return {coverage,findings,evidenceLoading}
}
