import { csrfHeader } from '../../../shared/api/csrf'
import { isUuid } from '../../iam/api/iam'

export type CatalogType = { id: string; code: string; name: string; description: string | null }
export type CatalogItem = {
  id: string; code: string; name: string; description: string | null
  sortOrder: number; metadata: Record<string, unknown>; version: number
}
export type CatalogNewItem = Omit<CatalogItem, 'id' | 'version'>
export type CatalogUpdate = Omit<CatalogItem, 'id' | 'code' | 'version'> & { expectedVersion: number }

const root = (org: string) => '/api/v1/organizations/' + encodeURIComponent(org) + '/catalogs'
const codePath = (value: string) => encodeURIComponent(value)

export class CatalogError extends Error {
  constructor(public readonly status: number) {
    super(status === 401 ? 'Chưa đăng nhập.' : status === 403
      ? 'Không có quyền catalog:read hoặc catalog:manage trong tổ chức này.'
      : status === 409 ? 'Dữ liệu đã thay đổi hoặc trùng mã; tải lại trước khi lưu.'
      : status === 404 ? 'Không tìm thấy danh mục.' : 'Lỗi API HTTP ' + status)
  }
}

async function request<T>(url: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(url, {
    credentials: 'same-origin', cache: 'no-store',
    ...init, headers: { Accept: 'application/json', ...init.headers },
  })
  if (!response.ok) throw new CatalogError(response.status)
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}

export function validateOrg(org: string): string {
  if (!isUuid(org)) throw new Error('Organization ID phải là UUID hợp lệ.')
  return org
}
export const types = (org: string, signal?: AbortSignal) =>
  request<CatalogType[]>(root(validateOrg(org)) + '/types', { signal })
export const items = (org: string, typeCode: string, signal?: AbortSignal) =>
  request<CatalogItem[]>(root(validateOrg(org)) + '/' + codePath(typeCode) + '/items', { signal })

async function write<T>(url: string, method: string, body?: object): Promise<T> {
  const csrf = await csrfHeader()
  return request<T>(url, { method, headers: { ...csrf, 'Content-Type': 'application/json' },
    ...(body ? { body: JSON.stringify(body) } : {}) })
}
export const createType = (org: string, body: { code: string; name: string; description: string }) =>
  write<{ id: string }>(root(validateOrg(org)) + '/types', 'POST', body)
export const createItem = (org: string, type: string, body: CatalogNewItem) =>
  write<{ id: string }>(root(validateOrg(org)) + '/' + codePath(type) + '/items', 'POST', body)
export const updateItem = (org: string, type: string, id: string, body: CatalogUpdate) =>
  write<void>(root(validateOrg(org)) + '/' + codePath(type) + '/items/' + id, 'PUT', body)
export async function deactivateItem(org: string, type: string, item: CatalogItem) {
  const csrf = await csrfHeader()
  await request<void>(root(validateOrg(org)) + '/' + codePath(type)
    + '/items/' + item.id + '?expectedVersion=' + item.version, {
      method: 'DELETE', headers: csrf,
    })
}
