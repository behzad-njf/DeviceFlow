import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { fetchAnalyticsOverview, type AnalyticsOverview } from '../../shared/api/ops'
import { scanAnomalies, type AnomalyFinding } from '../../shared/api/ai'
import { ApiError } from '../../shared/api/client'
import { Button } from '../../shared/ui/Form'
import {
  IconAlert,
  IconBuilding,
  IconDevices,
  IconInfo,
  IconQueue,
  IconSend,
  IconShield,
  IconSparkles,
  IconUsers,
} from '../../shared/ui/Icons'
import { useAuthStore } from '../../features/auth/authStore'
import { useLiveEvents } from '../../shared/ws/useLiveEvents'

export function OverviewPage() {
  const { t } = useTranslation()
  const user = useAuthStore((s) => s.user)
  const tenant = useAuthStore((s) => s.tenant)
  const role = useAuthStore((s) => s.role)
  const token = useAuthStore((s) => s.accessToken)
  const [stats, setStats] = useState<AnalyticsOverview | null>(null)
  const [findings, setFindings] = useState<AnomalyFinding[]>([])
  const [hasScanned, setHasScanned] = useState(false)
  const [scanBusy, setScanBusy] = useState(false)
  const [scanError, setScanError] = useState<string | null>(null)

  const refresh = useCallback(async () => {
    if (!token) return
    setStats(await fetchAnalyticsOverview(token))
  }, [token])

  useEffect(() => {
    void refresh().catch(() => undefined)
    const id = window.setInterval(() => {
      void refresh().catch(() => undefined)
    }, 30_000)
    return () => window.clearInterval(id)
  }, [refresh])

  useLiveEvents(['device.updated', 'device.health', 'message.updated', 'queue.updated'], () => {
    void refresh().catch(() => undefined)
  })

  async function onScan() {
    if (!token) return
    setScanBusy(true)
    setScanError(null)
    try {
      const res = await scanAnomalies(token, true)
      setFindings(res.results)
      setHasScanned(true)
    } catch (err) {
      setScanError(err instanceof ApiError ? err.message : t('overview.scanError'))
    } finally {
      setScanBusy(false)
    }
  }

  const series = stats?.series_7d ?? []
  const maxSent = Math.max(1, ...series.map((row) => Number(row.sent) || 0))

  return (
    <div>
      <div className="overview-hero">
        <header className="page-header">
          <h1>{t('overview.title')}</h1>
          <p>{t('overview.subtitle')}</p>
        </header>
      </div>

      <div className="meta-row">
        <span className="meta-chip is-brand">
          <IconUsers size={15} />
          {t('overview.welcome', { name: user?.name || user?.email })}
        </span>
        {tenant?.name ? (
          <span className="meta-chip">
            <IconBuilding size={15} />
            <span>{t('overview.tenant')}:</span>
            <strong>{tenant.name}</strong>
          </span>
        ) : null}
        {role ? (
          <span className="meta-chip">
            <IconShield size={15} />
            <span>{t('overview.role')}:</span>
            <strong>{role}</strong>
          </span>
        ) : null}
      </div>

      <div className="stat-row">
        <div className="stat-tile">
          <div className="stat-tile-head">
            <div className="label">{t('overview.statsOnline')}</div>
            <span className="stat-tile-icon is-success" aria-hidden="true">
              <IconDevices size={18} />
            </span>
          </div>
          <div className="value">{stats?.devices.online ?? t('overview.placeholder')}</div>
        </div>
        <div className="stat-tile">
          <div className="stat-tile-head">
            <div className="label">{t('overview.statsSent')}</div>
            <span className="stat-tile-icon is-info" aria-hidden="true">
              <IconSend size={18} />
            </span>
          </div>
          <div className="value">
            {stats?.messages.sent_today ?? t('overview.placeholder')}
          </div>
        </div>
        <div className="stat-tile">
          <div className="stat-tile-head">
            <div className="label">{t('overview.statsQueue')}</div>
            <span className="stat-tile-icon is-warning" aria-hidden="true">
              <IconQueue size={18} />
            </span>
          </div>
          <div className="value">
            {stats?.messages.queue_depth ?? t('overview.placeholder')}
          </div>
        </div>
      </div>

      <section className="panel panel-spaced" aria-labelledby="overview-ai-title">
        <div className="ai-panel-head">
          <div>
            <h2 className="ai-panel-title" id="overview-ai-title">
              <span className="ai-panel-title-icon" aria-hidden="true">
                <IconSparkles size={17} />
              </span>
              {t('overview.aiTitle')}
            </h2>
          </div>
          <Button
            type="button"
            variant="secondary"
            loading={scanBusy}
            disabled={scanBusy}
            onClick={() => void onScan()}
          >
            {scanBusy ? t('overview.aiScanning') : t('overview.aiScan')}
          </Button>
        </div>
        {scanError ? (
          <div className="auth-error" role="alert">
            {scanError}
          </div>
        ) : null}
        <div aria-live="polite">
          {findings.length ? (
            <ul className="ai-findings">
              {findings.map((f, i) => (
                <li key={`${f.type}-${i}`} className="ai-finding">
                  <IconAlert size={16} className="ai-finding-icon" />
                  <span>{f.explanation}</span>
                </li>
              ))}
            </ul>
          ) : (
            <div className="ai-empty">
              <IconInfo size={16} />
              <span>{hasScanned ? t('overview.aiNoFindings') : t('overview.aiScanHint')}</span>
            </div>
          )}
        </div>
      </section>

      <section className="panel" aria-labelledby="overview-series-title">
        <div className="section-head">
          <div>
            <h2 className="section-title" id="overview-series-title">
              {t('overview.seriesTitle')}
            </h2>
            <p className="muted-text">{t('overview.seriesHint')}</p>
          </div>
        </div>
        {series.length ? (
          <ol className="series-chart">
            {series.map((row) => {
              const sent = Number(row.sent) || 0
              const pct = Math.max(0, Math.min(100, Math.round((sent / maxSent) * 100)))
              return (
                <li key={String(row.day)} className="series-row">
                  <span className="series-row-label">{row.day}</span>
                  <span className="series-row-track" aria-hidden="true">
                    <span className="series-row-fill" style={{ width: `${pct}%` }} />
                  </span>
                  <strong
                    className="series-row-value"
                    aria-label={t('overview.seriesValue', { count: sent })}
                  >
                    {sent}
                  </strong>
                </li>
              )
            })}
          </ol>
        ) : (
          <p className="muted-text">{t('overview.seriesEmpty')}</p>
        )}
        <p className="phase-note">
          <IconInfo size={15} />
          <span>{t('overview.phaseNote')}</span>
        </p>
      </section>
    </div>
  )
}
