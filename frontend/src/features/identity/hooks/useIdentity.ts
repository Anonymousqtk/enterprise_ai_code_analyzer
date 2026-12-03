import { useEffect, useState } from 'react'
import { getIdentity, type IdentityState } from '../api/identity'

export function useIdentity() {
  const [state, setState] = useState<IdentityState>({ kind: 'loading' })
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    getIdentity(controller.signal).then((value) => {
      if (!controller.signal.aborted) setState(value)
    })
    return () => controller.abort()
  }, [revision])

  return { state, reload: () => setRevision((old) => old + 1) }
}
