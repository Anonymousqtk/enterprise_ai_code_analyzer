type Props = { tone: 'success' | 'warning' | 'neutral'; children: React.ReactNode }

export function StatusPill({ tone, children }: Props) {
  return <span className={'status-pill status-pill--' + tone}>{children}</span>
}
