export type PlatformStatus = {
  application: string
  phase: 'P03'
  status: 'FOUNDATION_READY'
  environment: string
  version: string
  observedAt: string
}

export class ApiResponseError extends Error {
  constructor(public readonly statusCode: number) {
    super('Platform API returned HTTP ' + statusCode)
  }
}

export async function getPlatformStatus(signal: AbortSignal): Promise<PlatformStatus> {
  const response = await fetch('/api/v1/platform/status', {
    headers: { Accept: 'application/json' },
    cache: 'no-store',
    signal,
  })
  if (!response.ok) {
    throw new ApiResponseError(response.status)
  }
  const value: unknown = await response.json()
  if (!isPlatformStatus(value)) {
    throw new Error('Platform API returned an invalid response')
  }
  return value
}

export function isPlatformStatus(value: unknown): value is PlatformStatus {
  if (typeof value !== 'object' || value === null) return false
  const body = value as Record<string, unknown>
  return body.phase === 'P03' && body.status === 'FOUNDATION_READY' &&
    typeof body.application === 'string' &&
    typeof body.environment === 'string' &&
    typeof body.version === 'string' &&
    typeof body.observedAt === 'string' &&
    !Number.isNaN(Date.parse(body.observedAt))
}
