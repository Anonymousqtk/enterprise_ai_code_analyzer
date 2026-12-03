import { useEffect, useState } from 'react'
import { Icon } from '../../shared/components/Icon'
import { CatalogSelect } from '../../shared/components/CatalogSelect'
import { StatusPill } from '../../shared/components/StatusPill'
import * as api from '../../features/catalog/api/catalog'
import type { CatalogType, CatalogItem } from '../../features/catalog/api/catalog'
import './catalog.css'

type Data = { kind: 'idle' | 'loading' | 'ready' | 'error'; message?: string }

export function CatalogPage() {
  const [orgInput, setOrgInput] = useState('')
  const [org, setOrg] = useState('')
  const [selected, setSelected] = useState('')
  const [list, setList] = useState<CatalogType[]>([])
  const [entries, setEntries] = useState<CatalogItem[]>([])
  const [state, setState] = useState<Data>({ kind: 'idle' })
  const [refresh, setRefresh] = useState(0)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  const [newTypeCode, setNewTypeCode] = useState('')
  const [newTypeName, setNewTypeName] = useState('')
  const [newCode, setNewCode] = useState('')
  const [newName, setNewName] = useState('')
  const [editing, setEditing] = useState<CatalogItem | null>(null)
  const [preview, setPreview] = useState('')

  useEffect(() => {
    if (!org) return
    const controller = new AbortController()
    setState({ kind: 'loading' })
    api.types(org, controller.signal)
      .then(values => {
        if (!controller.signal.aborted) {
          setList(values)
          setSelected(current => values.some(v => v.code === current) ? current : values[0]?.code ?? '')
          setState({ kind: 'ready' })
        }
      }).catch((reason: unknown) => {
        if (!controller.signal.aborted) setState({ kind: 'error',
          message: reason instanceof Error ? reason.message : 'Lỗi tải danh mục' })
      })
    return () => controller.abort()
  }, [org, refresh])

  useEffect(() => {
    if (!org || !selected || state.kind !== 'ready') { setEntries([]); return }
    const controller = new AbortController()
    api.items(org, selected, controller.signal).then(values => {
      if (!controller.signal.aborted) setEntries(values)
    }).catch((reason: unknown) => {
      if (!controller.signal.aborted) setState({
        kind: 'error', message: reason instanceof Error ? reason.message : 'Lỗi tải giá trị' })
    })
    return () => controller.abort()
  }, [org, selected, refresh, state.kind])

  async function execute(fn: () => Promise<unknown>, message: string) {
    setBusy(true);setNotice('')
    try { await fn(); setNotice(message);setRefresh(n => n + 1) }
    catch(reason) { setNotice(reason instanceof Error ? reason.message : 'Không thể thực hiện') }
    finally { setBusy(false) }
  }
  function loadOrg(event: React.FormEvent) {
    event.preventDefault()
    try { setOrg(api.validateOrg(orgInput.trim()));setNotice('') }
    catch(reason) { setNotice(reason instanceof Error ? reason.message : 'UUID không hợp lệ') }
  }
  const addType = (event: React.FormEvent) => {
    event.preventDefault()
    void execute(() => api.createType(org, {
      code: newTypeCode.trim(), name: newTypeName.trim(), description: '',
    }), 'Đã tạo loại danh mục.')
    setNewTypeCode('');setNewTypeName('')
  }
  const addItem = (event: React.FormEvent) => {
    event.preventDefault()
    void execute(() => api.createItem(org, selected, {
      code: newCode.trim(), name: newName.trim(), description: '', sortOrder: 0, metadata: {},
    }), 'Đã tạo giá trị.')
    setNewCode('');setNewName('')
  }
  const save = (event: React.FormEvent) => {
    event.preventDefault()
    if (!editing) return
    void execute(() => api.updateItem(org, selected, editing.id, {
      name: editing.name, description: editing.description,
      sortOrder: editing.sortOrder, metadata: editing.metadata,
      expectedVersion: editing.version,
    }), 'Đã cập nhật giá trị.')
    setEditing(null)
  }

  return <main id="main" className="dashboard" aria-labelledby="catalog-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P04 · DATABASE-DRIVEN CATALOGS</div>
      <h1 id="catalog-title">Catalog <span>Management</span></h1>
      <p>Quản lý danh mục từ PostgreSQL, kiểm soát quyền theo tổ chức, không hardcode giá trị nghiệp vụ.</p>
    </div><StatusPill tone="neutral">P04 · Scoped</StatusPill></section>
    <section className="panel catalog-heading">
      <div><div className="micro-label">ORGANIZATION CONTEXT</div>
        <h2>Chọn tổ chức</h2><p>Dùng Organization ID của P03 để truy cập danh mục thực tế.</p></div>
      <form onSubmit={loadOrg}><label htmlFor="catalog-org">Organization UUID</label>
        <input id="catalog-org" value={orgInput} onChange={e => setOrgInput(e.target.value)}
          placeholder="Organization ID từ local_rbac.py show" required/>
        <button type="submit">Tải danh mục</button></form>
    </section>
    {notice && <p role="status" className="catalog-notice">{notice}</p>}
    {!org && <section className="iam-empty"><Icon name="database" size={27}/>
      <strong>Chưa chọn tổ chức</strong><span>Đăng nhập OIDC và nhập Organization UUID để tải dữ liệu.</span>
    </section>}
    {state.kind === 'loading' && <section className="iam-empty" role="status">Đang tải danh mục...</section>}
    {state.kind === 'error' && <section className="iam-empty" role="alert">
      <strong>Không thể truy cập danh mục</strong><span>{state.message}</span>
      <button type="button" onClick={() => setRefresh(n => n + 1)}>Thử lại</button>
    </section>}
    {org && state.kind === 'ready' && <div className="catalog-columns">
      <section className="panel" aria-label="Loại danh mục">
        <div className="micro-label">CATALOG TYPES</div><h2>Loại danh mục</h2>
        <div className="catalog-types">{list.map(t => <button key={t.id} type="button"
          className={selected === t.code ? 'catalog-selected' : ''}
          onClick={() => setSelected(t.code)}>{t.name}<small>{t.code}</small></button>)}</div>
        {!list.length && <p>Chưa có danh mục nào trong tổ chức.</p>}
        <form onSubmit={addType} className="catalog-form">
          <h3>Thêm loại danh mục</h3>
          <label htmlFor="new-type-code">Mã kỹ thuật (VD: PROGRAMMING_LANGUAGE)</label>
          <input id="new-type-code" maxLength={64} value={newTypeCode}
            onChange={e => setNewTypeCode(e.target.value.toUpperCase())} required/>
          <label htmlFor="new-type-name">Tên hiển thị</label>
          <input id="new-type-name" maxLength={160} value={newTypeName}
            onChange={e => setNewTypeName(e.target.value)} required/>
          <button disabled={busy} type="submit">Thêm loại danh mục</button>
        </form>
      </section>
      <section className="panel" aria-label="Giá trị danh mục">
        <div className="micro-label">CATALOG VALUES</div><h2>{selected || 'Chọn danh mục'}</h2>
        <div className="catalog-table-wrap"><table className="catalog-table"><thead>
          <tr><th>Mã</th><th>Giá trị</th><th>Thứ tự</th><th>Phiên bản</th><th>Thao tác</th></tr>
        </thead><tbody>
        {entries.map(item => <tr key={item.id}><td><code>{item.code}</code></td><td>{item.name}</td>
          <td>{item.sortOrder}</td><td>v{item.version}</td><td>
            <button type="button" onClick={() => setEditing(item)}>Sửa</button>
            <button type="button" disabled={busy} onClick={() => {
              if (window.confirm('Vô hiệu hóa giá trị này?')) void execute(
                () => api.deactivateItem(org, selected, item), 'Đã vô hiệu hóa.')
            }}>Tắt</button></td></tr>)}
        {!entries.length && <tr><td colSpan={5}>Chưa có giá trị đang hoạt động.</td></tr>}
        </tbody></table></div>
        {editing && <form onSubmit={save} className="catalog-form">
          <h3>Sửa {editing.code}</h3><label htmlFor="edit-name">Tên</label>
          <input id="edit-name" value={editing.name} required
            onChange={e => setEditing({ ...editing, name: e.target.value })}/>
          <label htmlFor="edit-order">Thứ tự</label>
          <input id="edit-order" type="number" min="0" value={editing.sortOrder}
            onChange={e => setEditing({ ...editing, sortOrder: Number(e.target.value) })}/>
          <button type="submit" disabled={busy}>Lưu (v{editing.version})</button>
          <button type="button" onClick={() => setEditing(null)}>Hủy</button>
        </form>}
        {selected && <CatalogSelect id="catalog-preview" label="Xem trước lựa chọn cho các màn hình khác"
          value={entries.some(item => item.code === preview) ? preview : ''}
          options={entries} onChange={setPreview} />}
        {selected && <form onSubmit={addItem} className="catalog-form">
          <h3>Thêm giá trị</h3><label htmlFor="new-item-code">Mã (VD: JAVA)</label>
          <input id="new-item-code" value={newCode} maxLength={64}
            onChange={e => setNewCode(e.target.value.toUpperCase())} required/>
          <label htmlFor="new-item-name">Tên (VD: Java)</label>
          <input id="new-item-name" value={newName} maxLength={160}
            onChange={e => setNewName(e.target.value)} required/>
          <button disabled={busy} type="submit">Thêm giá trị</button>
        </form>}
      </section>
    </div>}
    <footer className="dashboard-footer"><span>P04 · PostgreSQL view / optimistic locking / audit</span>
      <span>Code analyzers remain planned</span></footer>
  </main>
}
