import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '../../shared/api/client'
import {
  createAgentRelease,
  pushOta,
  updateAgentRelease,
  type AgentRelease,
} from '../../shared/api/extensibility'
import { Button, Field, TextInput } from '../../shared/ui/Form'
import { Modal } from '../../shared/ui/Modal'

type Props = {
  open: boolean
  onClose: () => void
  token: string
  deviceId: string
  releases: AgentRelease[]
  onChanged?: () => void
}

export function OtaModal({
  open,
  onClose,
  token,
  deviceId,
  releases,
  onChanged,
}: Props) {
  const { t } = useTranslation()
  const [otaVersion, setOtaVersion] = useState('0.9.0-mock')
  const [otaUrl, setOtaUrl] = useState('https://example.com/agent.apk')
  const [rolloutPercent, setRolloutPercent] = useState('100')
  const [targetIds, setTargetIds] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function parseIds(raw: string): string[] {
    return raw
      .split(/[,\s]+/)
      .map((s) => s.trim())
      .filter(Boolean)
  }

  async function onCreateRelease() {
    setBusy(true)
    setError(null)
    try {
      await createAgentRelease(token, {
        version: otaVersion,
        download_url: otaUrl,
        changelog: 'Dashboard OTA release',
        rollout_percent: Math.min(100, Math.max(0, Number(rolloutPercent) || 0)),
        target_device_ids: parseIds(targetIds),
      })
      onChanged?.()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  async function onToggleRelease(release: AgentRelease) {
    setBusy(true)
    setError(null)
    try {
      await updateAgentRelease(token, release.id, { is_active: !release.is_active })
      onChanged?.()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  async function onPushOta(releaseId?: string) {
    setBusy(true)
    setError(null)
    try {
      await pushOta(token, deviceId, releaseId)
      onChanged?.()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open={open}
      title={t('detail.ota')}
      onClose={() => {
        if (!busy) onClose()
      }}
      footer={
        <Button type="button" variant="ghost" disabled={busy} onClick={onClose}>
          {t('detail.ussdDone')}
        </Button>
      }
    >
      <p className="muted-text" style={{ marginBottom: 12 }}>
        {t('detail.otaHint')}
      </p>
      <div className="toolbar" style={{ flexDirection: 'column', alignItems: 'stretch' }}>
        <Field label={t('detail.otaVersion')} htmlFor="ota-ver">
          <TextInput
            id="ota-ver"
            value={otaVersion}
            onChange={(e) => setOtaVersion(e.target.value)}
          />
        </Field>
        <Field label={t('detail.otaUrl')} htmlFor="ota-url">
          <TextInput id="ota-url" value={otaUrl} onChange={(e) => setOtaUrl(e.target.value)} />
        </Field>
        <Field label={t('detail.otaRollout')} htmlFor="ota-rollout">
          <TextInput
            id="ota-rollout"
            type="number"
            value={rolloutPercent}
            onChange={(e) => setRolloutPercent(e.target.value)}
          />
        </Field>
        <Field label={t('detail.otaTargets')} htmlFor="ota-targets">
          <TextInput
            id="ota-targets"
            value={targetIds}
            onChange={(e) => setTargetIds(e.target.value)}
            placeholder="uuid, uuid"
          />
        </Field>
        <div className="toolbar">
          <Button type="button" disabled={busy} onClick={() => void onCreateRelease()}>
            {t('detail.otaPublish')}
          </Button>
          <Button
            type="button"
            variant="secondary"
            disabled={busy}
            onClick={() => void onPushOta(releases[0]?.id)}
          >
            {t('detail.otaPush')}
          </Button>
        </div>
      </div>
      {releases[0] ? (
        <p className="muted-text" style={{ marginTop: 8 }}>
          {t('detail.otaLatest')}: {releases[0].version}
        </p>
      ) : null}
      {releases.length ? (
        <div style={{ marginTop: 16 }}>
          <h3 style={{ fontSize: 14, marginBottom: 8 }}>{t('detail.otaReleases')}</h3>
          {releases.map((release) => (
            <div
              key={release.id}
              style={{
                padding: '8px 0',
                borderTop: '1px solid var(--border, #e5e7eb)',
              }}
            >
              <div>
                <strong>{release.version}</strong>{' '}
                <span className="muted-text" style={{ fontSize: 12 }}>
                  {release.is_active ? t('detail.otaActive') : t('detail.otaStopped')} ·{' '}
                  {release.rollout_percent}% ·{' '}
                  {release.target_device_ids?.length
                    ? t('detail.otaTargetCount', { count: release.target_device_ids.length })
                    : t('detail.otaAllDevices')}
                </span>
              </div>
              <div className="toolbar" style={{ marginTop: 6 }}>
                <Button
                  type="button"
                  variant="secondary"
                  disabled={busy}
                  onClick={() => void onPushOta(release.id)}
                >
                  {t('detail.otaPushThis')}
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  disabled={busy}
                  onClick={() => void onToggleRelease(release)}
                >
                  {release.is_active ? t('detail.otaStop') : t('detail.otaEnable')}
                </Button>
              </div>
            </div>
          ))}
        </div>
      ) : null}
      {error ? <div className="auth-error" style={{ marginTop: 12 }}>{error}</div> : null}
    </Modal>
  )
}
