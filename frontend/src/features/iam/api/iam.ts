export type RolePermission = {
  roleCode: string
  roleName: string
  permissionCode: string | null
}
export type Membership = {
  id: number
  issuer: string
  subject: string
  roleCode: string
  projectId: string | null
}
export type Assignment = {
  issuer: string
  subject: string
  roleCode: string
  projectId: string | null
}
export const isUuid = (value: string) => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(value)

export class IamApiError extends Error {
  constructor(readonly status: number) {
    super(status === 401 ? 'Bạn chưa đăng nhập.' : status === 403
      ? 'Tài khoản không có quyền trong tổ chức này.' : 'API lỗi HTTP ' + status)
  }
}

async function request<T>(url: string, signal?: AbortSignal, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    credentials: 'same-origin', cache: 'no-store',
    headers: { Accept: 'application/json', ...init?.headers },
    signal, ...init,
  })
  if (!response.ok) throw new IamApiError(response.status)
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

async function csrfHeader(): Promise<Record<string, string>> {
  const csrf = await request<{ headerName: string; token: string }>('/api/v1/identity/csrf')
  if (csrf.headerName !== 'X-CSRF-TOKEN' || !csrf.token) throw new Error('CSRF token không hợp lệ')
  return { [csrf.headerName]: csrf.token }
}
const root = (org: string) => '/api/v1/organizations/' + encodeURIComponent(org)

export async function loadIam(org: string, signal: AbortSignal) {
  const [roles, members] = await Promise.all([
    request<RolePermission[]>(root(org) + '/permissions/matrix', signal),
    request<Membership[]>(root(org) + '/memberships', signal),
  ])
  if (!Array.isArray(roles) || !Array.isArray(members)) throw new Error('IAM API trả về dữ liệu sai.')
  return { roles, members }
}
export async function grantMembership(org: string, input: Assignment) {
  const csrf = await csrfHeader()
  return request<{ membershipId: number }>(root(org) + '/memberships', undefined, {
    method: 'POST', headers: { 'Content-Type': 'application/json', ...csrf },
    body: JSON.stringify(input),
  })
}
export async function revokeMembership(org: string, membershipId: number) {
  const csrf = await csrfHeader()
  return request<void>(root(org) + '/memberships/' + membershipId, undefined, {
    method: 'DELETE', headers: csrf,
  })
}
