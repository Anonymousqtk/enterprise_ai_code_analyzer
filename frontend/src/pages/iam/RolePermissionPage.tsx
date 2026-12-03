import { useMemo, useState } from 'react'
import { grantMembership, isUuid, revokeMembership } from '../../features/iam/api/iam'
import { useIam } from '../../features/iam/hooks/useIam'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'

export function RolePermissionPage() {
  const [orgInput, setOrgInput] = useState('')
  const [org, setOrg] = useState<string | null>(null)
  const [issuer, setIssuer] = useState('http://127.0.0.1:8180/realms/atlas-dev')
  const [subject, setSubject] = useState('')
  const [roleCode, setRoleCode] = useState('')
  const [project, setProject] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const { state, reload } = useIam(org)

  const permissionCodes = useMemo(() => state.kind === 'ready'
    ? [...new Set(state.roles.map((x) => x.permissionCode).filter((x): x is string => Boolean(x)))].sort()
    : [], [state])
  const roles = state.kind === 'ready'
    ? [...new Map(state.roles.map((x) => [x.roleCode, x.roleName])).entries()]
    : []

  async function assign(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!org || !roleCode || !subject.trim() || !issuer.trim()) return
    if (project && !isUuid(project)) { setNotice('Project ID phải là UUID.'); return }
    setBusy(true); setNotice('')
    try {
      await grantMembership(org, { issuer: issuer.trim(), subject: subject.trim(),
        roleCode, projectId: project.trim() || null })
      setNotice('Đã cấp quyền và ghi nhận audit.')
      setSubject(''); setProject(''); reload()
    } catch (reason) {
      setNotice(reason instanceof Error ? reason.message : 'Không thể cấp quyền.')
    } finally { setBusy(false) }
  }
  async function revoke(id: number) {
    if (!org || !window.confirm('Thu hồi quyền này?')) return
    setBusy(true); setNotice('')
    try {
      await revokeMembership(org, id)
      setNotice('Đã thu hồi quyền và ghi nhận audit.'); reload()
    } catch (reason) {
      setNotice(reason instanceof Error ? reason.message : 'Không thể thu hồi.')
    } finally { setBusy(false) }
  }

  return (
    <main className="dashboard" id="main" aria-labelledby="iam-title">
      <section className="page-heading">
        <div><div className="eyebrow"><span className="eyebrow-line"/> P03 · AUTHORITY & RESOURCE ACCESS</div>
          <h1 id="iam-title">Role & <span>Permission Matrix</span></h1>
          <p>Quyền được xác minh tại backend dựa trên danh tính OIDC, tổ chức và dự án. Không tin quyền từ giao diện.</p>
        </div>
        <StatusPill tone="warning">Protected · P03</StatusPill>
      </section>
      <section className="iam-hero">
        <div><div className="hero-tag"><span className="pulse-dot"/> ZERO TRUST ACCESS</div>
          <h2>Every permission.<br/><em>Every resource. Verified.</em></h2>
          <p>Roles and permissions are persisted in PostgreSQL. Access decisions check real memberships with explicit organization and project boundaries.</p>
        </div>
        <div className="iam-hero-mark" aria-hidden="true"><Icon name="shield" size={86}/></div>
      </section>
      <section className="panel iam-lookup" aria-labelledby="org-label">
        <div><div className="micro-label">ORGANIZATION CONTEXT</div><h2 id="org-label">Chọn tổ chức cần kiểm tra</h2><p>Nhập Organization UUID được tạo bởi script bootstrap. Không có dữ liệu mẫu giả trên giao diện.</p></div>
        <form className="iam-lookup-form" onSubmit={(event) => { event.preventDefault(); setOrg(isUuid(orgInput.trim()) ? orgInput.trim() : null); setNotice(isUuid(orgInput.trim()) ? '' : 'Organization ID phải là UUID hợp lệ.') }}>
          <label htmlFor="organization-id">Organization ID</label>
          <input id="organization-id" value={orgInput} onChange={(event) => setOrgInput(event.target.value)} placeholder="00000000-0000-0000-0000-000000000000" required />
          <button type="submit"><Icon name="scan" size={17}/> Xem phân quyền</button>
        </form>
      </section>
      {notice && <p className="iam-notice" role="status">{notice}</p>}
      {!org && <section className="iam-empty"><Icon name="shield" size={28}/><strong>Chưa chọn tổ chức</strong><span>Đăng nhập OIDC và nhập Organization UUID để tải ma trận quyền thực tế.</span></section>}
      {org && state.kind === 'loading' && <section className="iam-empty" role="status">Đang kiểm tra quyền và tải dữ liệu từ PostgreSQL…</section>}
      {org && state.kind === 'error' && <section className="iam-empty" role="alert"><Icon name="shield" size={27}/><strong>Không thể truy cập ma trận</strong><span>{state.message}</span><button type="button" className="refresh-button" onClick={reload}>Thử lại</button></section>}
      {state.kind === 'ready' && (
        <>
          <section className="panel iam-matrix" aria-labelledby="matrix-title">
            <div className="iam-section-title"><div><div className="micro-label">DATABASE POLICY</div><h2 id="matrix-title">Ma trận Role × Authority</h2></div><StatusPill tone="success">Verified from API</StatusPill></div>
            <div className="iam-scroll"><table><thead><tr><th scope="col">Role</th>{permissionCodes.map((p) => <th scope="col" key={p}>{p}</th>)}</tr></thead><tbody>
              {roles.map(([code, name]) => <tr key={code}><th scope="row"><strong>{name}</strong><small>{code}</small></th>{permissionCodes.map((p) => <td key={p} className="iam-cell">{state.roles.some((x) => x.roleCode === code && x.permissionCode === p) ? <span className="iam-allowed" aria-label="Allowed"><Icon name="check" size={16}/></span> : <span className="iam-denied" aria-label="Denied">–</span>}</td>)}</tr>)}
            </tbody></table></div>
          </section>
          <section className="iam-columns">
            <article className="panel iam-members"><div className="iam-section-title"><div><div className="micro-label">SCOPED ASSIGNMENTS</div><h2>Thành viên & quyền</h2></div><StatusPill tone="neutral">{state.members.length} memberships</StatusPill></div>
              <div className="iam-scroll"><table><thead><tr><th>Subject</th><th>Role</th><th>Scope</th><th>Action</th></tr></thead><tbody>
                {state.members.map((m) => <tr key={m.id}><td><strong className="iam-subject">{m.subject}</strong><small>{m.issuer}</small></td><td>{m.roleCode}</td><td>{m.projectId ?? 'Organization'}</td><td><button type="button" className="iam-revoke" disabled={busy} onClick={() => void revoke(m.id)}>Revoke</button></td></tr>)}
                {!state.members.length && <tr><td colSpan={4}>Không có membership nào trong tổ chức.</td></tr>}
              </tbody></table></div>
            </article>
            <article className="panel iam-grant"><div className="micro-label">ACCESS ADMINISTRATION</div><h2>Cấp role cho thành viên</h2><p>Yêu cầu quyền <code>role:assign</code>. Chỉ cấp được cho principal đã provision và project thuộc cùng tổ chức.</p>
              <form onSubmit={(event) => { void assign(event) }}>
                <label htmlFor="grant-issuer">Issuer</label><input id="grant-issuer" required value={issuer} onChange={(e) => setIssuer(e.target.value)}/>
                <label htmlFor="grant-subject">Subject (IdP sub)</label><input id="grant-subject" required value={subject} onChange={(e) => setSubject(e.target.value)} placeholder="OIDC subject" />
                <label htmlFor="grant-role">Role</label><select id="grant-role" required value={roleCode} onChange={(e) => setRoleCode(e.target.value)}><option value="">Chọn role</option>{roles.map(([code,name]) => <option key={code} value={code}>{name}</option>)}</select>
                <label htmlFor="grant-project">Project UUID (để trống = tổ chức)</label><input id="grant-project" value={project} onChange={(e) => setProject(e.target.value)} placeholder="Optional project UUID"/>
                <button type="submit" disabled={busy}>{busy ? 'Đang lưu…' : 'Cấp quyền'} <Icon name="arrow" size={16}/></button>
              </form>
            </article>
          </section>
        </>
      )}
      <footer className="dashboard-footer"><span>P03 · Identity + database-authorized access</span><span>P04 catalogs / P05 projects remain planned</span></footer>
    </main>
  )
}
