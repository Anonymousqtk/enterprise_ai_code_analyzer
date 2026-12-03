import { useState } from 'react'
import { useIdentity } from '../../features/identity/hooks/useIdentity'
import { logout } from '../../features/identity/api/identity'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'

export function IdentityPage() {
  const { state, reload } = useIdentity()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const signOut = async () => {
    setBusy(true)
    setError('')
    try {
      await logout()
      reload()
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Không thể đăng xuất.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <main id="main" className="dashboard" aria-labelledby="identity-heading">
      <section className="page-heading">
        <div>
          <div className="eyebrow"><span className="eyebrow-line" /> P02 · IDENTITY & AUTHENTICATION</div>
          <h1 id="identity-heading">Account <span>Security</span></h1>
          <p>Đăng nhập bằng nhà cung cấp OIDC đáng tin cậy. Không lưu mật khẩu hoặc JWT trong trình duyệt.</p>
        </div>
        <StatusPill tone={state.kind === 'signed-in' ? 'success' : 'warning'}>
          {state.kind === 'signed-in' ? 'Authenticated' : 'Not authenticated'}
        </StatusPill>
      </section>
      <section className="identity-layout">
        <article className="identity-panel">
          <span className="identity-symbol"><Icon name="shield" size={32} /></span>
          <p className="micro-label">SECURE SIGN-IN</p>
          <h2>Manage your identity</h2>
          {state.kind === 'loading' && <p role="status">Đang xác minh phiên đăng nhập…</p>}
          {state.kind === 'anonymous' && (
            <>
              <p>Chưa có phiên xác thực. Bạn sẽ được chuyển sang nhà cung cấp danh tính để đăng nhập.</p>
              <a className="identity-action" href="/oauth2/authorization/enterprise">
                Đăng nhập với OIDC <Icon name="arrow" size={17} />
              </a>
              <p className="identity-note">Yêu cầu cấu hình <code>SPRING_PROFILES_ACTIVE=oidc</code> và nhà cung cấp OIDC thật. Không có tài khoản demo hoặc cơ chế bỏ qua xác thực.</p>
            </>
          )}
          {state.kind === 'signed-in' && (
            <>
              <dl className="detail-list">
                <div><dt>Display name</dt><dd>{state.user.displayName}</dd></div>
                <div><dt>Subject</dt><dd className="identity-truncated">{state.user.subject}</dd></div>
                <div><dt>Email</dt><dd>{state.user.email ?? 'Không được cung cấp'}</dd></div>
                <div><dt>Authentication</dt><dd>{state.user.source}</dd></div>
              </dl>
              <button type="button" className="identity-action" disabled={busy || state.user.source !== 'oidc-session'} onClick={signOut}>
                {busy ? 'Đang đăng xuất…' : 'Đăng xuất phiên cục bộ'} <Icon name="arrow" size={17} />
              </button>
              {state.user.source === 'jwt' && <p className="identity-note">Bearer token được cấp bên ngoài ứng dụng. Hủy bỏ tại nhà cung cấp danh tính.</p>}
            </>
          )}
          {state.kind === 'error' && (
            <div role="alert">
              <p>{state.message}</p>
              <button className="refresh-button" type="button" onClick={reload}>Thử lại</button>
            </div>
          )}
          {error && <p role="alert" className="error-detail">{error}</p>}
        </article>
        <aside className="identity-details">
          <div className="micro-label">IDENTITY SECURITY BOUNDARIES</div>
          <h2>Secure by default</h2>
          <div className="identity-feature"><Icon name="check" /><div><strong>Trusted OIDC provider</strong><small>Authorization Code, PKCE and server-managed session handled by Spring Security.</small></div></div>
          <div className="identity-feature"><Icon name="check" /><div><strong>Verified JWT</strong><small>Issuer, signature, expiry and API audience verified before access.</small></div></div>
          <div className="identity-feature"><Icon name="check" /><div><strong>No browser token storage</strong><small>HttpOnly session cookies, protected POST logout with CSRF token.</small></div></div>
          <div className="scope-note"><Icon name="clock"/><span>Vai trò, quyền hạn, quản lý người dùng, phân quyền theo dự án và tenant nằm ở P03. Chưa đủ điều kiện triển khai production.</span></div>
        </aside>
      </section>
    </main>
  )
}
