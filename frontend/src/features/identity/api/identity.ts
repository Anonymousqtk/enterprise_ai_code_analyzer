export type IdentityProfile = {
  subject: string
  displayName: string
  email: string | null
  source: 'oidc-session' | 'jwt'
}
export type IdentityState =
  | { kind: 'loading' }
  | { kind: 'anonymous' }
  | { kind: 'signed-in'; user: IdentityProfile }
  | { kind: 'error'; message: string }

export async function getIdentity(signal: AbortSignal): Promise<IdentityState> {
  try {
    const response = await fetch('/api/v1/identity/me', {
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
      cache: 'no-store',
      signal,
    })
    if (response.status === 401) return { kind: 'anonymous' }
    if (!response.ok) return { kind: 'error', message: 'Không thể xác minh phiên đăng nhập.' }
    const value: unknown = await response.json()
    if (!isIdentity(value)) return { kind: 'error', message: 'Phản hồi định danh không hợp lệ.' }
    return { kind: 'signed-in', user: value }
  } catch (error) {
    if (signal.aborted) return { kind: 'loading' }
    return { kind: 'error', message: error instanceof Error ? error.message : 'Lỗi kết nối.' }
  }
}

export function isIdentity(value: unknown): value is IdentityProfile {
  if (!value || typeof value !== 'object') return false
  const entry = value as Record<string, unknown>
  return typeof entry.subject === 'string' && entry.subject.length > 0 &&
    typeof entry.displayName === 'string' &&
    (entry.email === null || typeof entry.email === 'string') &&
    (entry.source === 'oidc-session' || entry.source === 'jwt')
}

type CsrfResponse = { headerName: string; token: string }
function isCsrf(value: unknown): value is CsrfResponse {
  if (!value || typeof value !== 'object') return false
  const entry = value as Record<string, unknown>
  return entry.headerName === 'X-CSRF-TOKEN' && typeof entry.token === 'string' &&
    entry.token.length > 0
}

export async function logout(): Promise<void> {
  const csrfResponse = await fetch('/api/v1/identity/csrf', {
    credentials: 'same-origin',
    cache: 'no-store',
    headers: { Accept: 'application/json' },
  })
  if (!csrfResponse.ok) throw new Error('Không thể lấy CSRF token.')
  const token: unknown = await csrfResponse.json()
  if (!isCsrf(token)) throw new Error('CSRF token không hợp lệ.')
  const response = await fetch('/api/v1/identity/logout', {
    method: 'POST',
    credentials: 'same-origin',
    redirect: 'follow',
    headers: { [token.headerName]: token.token },
  })
  if (!response.ok) throw new Error('Đăng xuất không thành công.')
}
