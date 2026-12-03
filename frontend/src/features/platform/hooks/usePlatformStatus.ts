import { useCallback, useEffect, useState } from 'react'
import { getPlatformStatus, type PlatformStatus } from '../../../shared/api/platform'

type LoadState =
  | { kind: 'loading' }
  | { kind: 'online'; data: PlatformStatus }
  | { kind: 'offline'; message: string }

export function usePlatformStatus() {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState<LoadState>({ kind: 'loading' })

  const refresh = useCallback(() => setAttempt((previous) => previous + 1), [])

  useEffect(() => {
    const controller = new AbortController()
    setResult({ kind: 'loading' })
    getPlatformStatus(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setResult({ kind: 'online', data })
      })
      .catch((error: unknown) => {
        if (!controller.signal.aborted) {
          setResult({
            kind: 'offline',
            message: error instanceof Error ? error.message : 'Unable to reach the API',
          })
        }
      })
    return () => controller.abort()
  }, [attempt])

  return { result, refresh }
}
