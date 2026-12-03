export async function csrfHeader(): Promise<Record<string, string>> {
  const response = await fetch('/api/v1/identity/csrf', {
    credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'application/json' },
  })
  if (!response.ok) throw new Error('Không thể lấy CSRF token.')
  const body: unknown = await response.json()
  if (!body || typeof body !== 'object') throw new Error('CSRF token không hợp lệ.')
  const csrf = body as Record<string, unknown>
  if (csrf.headerName !== 'X-CSRF-TOKEN' || typeof csrf.token !== 'string' || !csrf.token) {
    throw new Error('CSRF token không hợp lệ.')
  }
  return { 'X-CSRF-TOKEN': csrf.token }
}
