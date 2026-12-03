import { useEffect, useState } from 'react'
import { loadIam, type Membership, type RolePermission } from '../api/iam'

type State =
  | { kind: 'idle' }
  | { kind: 'loading' }
  | { kind: 'ready'; roles: RolePermission[]; members: Membership[] }
  | { kind: 'error'; message: string }

export function useIam(org: string | null) {
  const [revision, setRevision] = useState(0)
  const [state, setState] = useState<State>({ kind: 'idle' })
  useEffect(() => {
    if (!org) return
    const controller = new AbortController()
    setState({ kind: 'loading' })
    loadIam(org, controller.signal)
      .then(({ roles, members }) => {
        if (!controller.signal.aborted) setState({ kind: 'ready', roles, members })
      })
      .catch((reason: unknown) => {
        if (!controller.signal.aborted) {
          setState({ kind: 'error', message: reason instanceof Error ? reason.message : 'Lỗi tải IAM' })
        }
      })
    return () => controller.abort()
  }, [org, revision])
  return { state, reload: () => setRevision((n) => n + 1) }
}
