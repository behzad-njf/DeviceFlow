import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '../../shared/api/client'
import { listDevices, type Device } from '../../shared/api/devices'
import { listAgentReleases, type AgentRelease } from '../../shared/api/extensibility'
import {
  createGroup,
  deleteGroup,
  listGroups,
  runGroupAction,
  updateGroup,
  type DeviceGroup,
} from '../../shared/api/groups'
import { useAuthStore } from '../../features/auth/authStore'
import { Button, Field, TextInput } from '../../shared/ui/Form'

const CONTROL_ACTIONS = [
  'sync',
  'restart_agent',
  'refresh_sim',
  'enable_logs',
  'clear_queue',
  'hide_launcher',
  'show_launcher',
  'lock_ui',
  'unlock_ui',
  'set_passcode',
  'clear_passcode',
  'set_dialer_code',
]

export function GroupsPage() {
  const { t } = useTranslation()
  const token = useAuthStore((s) => s.accessToken)
  const [groups, setGroups] = useState<DeviceGroup[]>([])
  const [devices, setDevices] = useState<Device[]>([])
  const [releases, setReleases] = useState<AgentRelease[]>([])
  const [name, setName] = useState('')
  const [selectedIds, setSelectedIds] = useState<string[]>([])
  const [editingId, setEditingId] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [actionGroupId, setActionGroupId] = useState('')
  const [action, setAction] = useState('sync')
  const [to, setTo] = useState('')
  const [text, setText] = useState('')
  const [passcode, setPasscode] = useState('')
  const [dialerCode, setDialerCode] = useState('')
  const [releaseId, setReleaseId] = useState('')

  const refresh = useCallback(async () => {
    if (!token) return
    const [g, d, r] = await Promise.all([
      listGroups(token),
      listDevices(token),
      listAgentReleases(token),
    ])
    setGroups(g.results)
    setDevices(d.results)
    setReleases(r.results)
    setActionGroupId((prev) => {
      if (prev && g.results.some((x) => x.id === prev)) return prev
      return g.results[0]?.id ?? ''
    })
  }, [token])

  useEffect(() => {
    void refresh().catch((err) => {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    })
  }, [refresh, t])

  function toggleDevice(id: string) {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id],
    )
  }

  function resetForm() {
    setName('')
    setSelectedIds([])
    setEditingId(null)
  }

  function startEdit(group: DeviceGroup) {
    setEditingId(group.id)
    setName(group.name)
    setSelectedIds(group.device_ids)
    setError(null)
    setNotice(null)
  }

  async function onSave() {
    if (!token || !name.trim()) return
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      if (editingId) {
        await updateGroup(token, editingId, { name: name.trim(), device_ids: selectedIds })
        setNotice(t('groups.saved'))
      } else {
        await createGroup(token, { name: name.trim(), device_ids: selectedIds })
        setNotice(t('groups.created'))
      }
      resetForm()
      await refresh()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  async function onDelete(group: DeviceGroup) {
    if (!token) return
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      await deleteGroup(token, group.id)
      if (editingId === group.id) resetForm()
      await refresh()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  async function onRunAction() {
    if (!token || !actionGroupId) return
    setBusy(true)
    setError(null)
    setNotice(null)
    const params: Record<string, unknown> = {}
    if (action === 'send_sms') {
      params.to = to.trim()
      params.text = text
    } else if (action === 'set_passcode') {
      params.passcode = passcode.trim()
    } else if (action === 'set_dialer_code') {
      params.code = dialerCode.trim()
    } else if (action === 'install_update' && releaseId) {
      params.release_id = releaseId
    }
    try {
      const result = await runGroupAction(token, actionGroupId, action, params)
      const group = groups.find((g) => g.id === actionGroupId)
      setNotice(
        t('groups.actionDone', {
          name: group?.name || '',
          count: result.count ?? 1,
        }),
      )
      await refresh()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('common.error'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div>
      <header className="page-header">
        <h1>{t('groups.title')}</h1>
        <p>{t('groups.subtitle')}</p>
      </header>

      {error ? <div className="auth-error">{error}</div> : null}
      {notice ? <div className="auth-success">{notice}</div> : null}

      <section className="panel" style={{ marginBottom: 20 }}>
        <h2 style={{ fontSize: 16, marginBottom: 12 }}>
          {editingId ? t('groups.editTitle') : t('groups.createTitle')}
        </h2>
        <div className="toolbar">
          <Field label={t('groups.name')} htmlFor="group-name">
            <TextInput
              id="group-name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('groups.namePlaceholder')}
            />
          </Field>
          <Button type="button" disabled={busy || !name.trim()} onClick={() => void onSave()}>
            {editingId ? t('groups.save') : t('groups.create')}
          </Button>
          {editingId ? (
            <Button type="button" variant="ghost" disabled={busy} onClick={resetForm}>
              {t('groups.cancel')}
            </Button>
          ) : null}
        </div>
        <Field label={t('groups.devices')}>
          <div
            style={{
              maxHeight: 180,
              overflow: 'auto',
              border: '1px solid var(--border, #e5e7eb)',
              borderRadius: 8,
              padding: 8,
            }}
          >
            {devices.map((device) => (
              <label
                key={device.id}
                style={{ display: 'flex', gap: 8, alignItems: 'center', padding: '3px 0' }}
              >
                <input
                  type="checkbox"
                  checked={selectedIds.includes(device.id)}
                  onChange={() => toggleDevice(device.id)}
                />
                <span>
                  {device.name} <span className="muted-text">({device.status})</span>
                </span>
              </label>
            ))}
            {!devices.length ? (
              <span className="muted-text">{t('groups.noDevices')}</span>
            ) : null}
          </div>
        </Field>
      </section>

      <section className="panel" style={{ marginBottom: 20 }}>
        <h2 style={{ fontSize: 16, marginBottom: 12 }}>{t('groups.listTitle')}</h2>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>{t('groups.name')}</th>
                <th>{t('groups.devices')}</th>
                <th>{t('groups.colActions')}</th>
              </tr>
            </thead>
            <tbody>
              {groups.map((group) => (
                <tr key={group.id}>
                  <td>{group.name}</td>
                  <td>
                    {devices
                      .filter((d) => group.device_ids.includes(d.id))
                      .map((d) => d.name)
                      .join(', ') || '—'}
                  </td>
                  <td className="row-actions">
                    <button
                      type="button"
                      className="df-btn df-btn-ghost"
                      disabled={busy}
                      onClick={() => startEdit(group)}
                    >
                      {t('groups.edit')}
                    </button>
                    <button
                      type="button"
                      className="df-btn df-btn-ghost"
                      disabled={busy}
                      onClick={() => void onDelete(group)}
                    >
                      {t('groups.delete')}
                    </button>
                  </td>
                </tr>
              ))}
              {!groups.length ? (
                <tr>
                  <td colSpan={3}>{t('groups.empty')}</td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </section>

      <section className="panel">
        <h2 style={{ fontSize: 16, marginBottom: 12 }}>{t('groups.actionsTitle')}</h2>
        <div className="toolbar">
          <Field label={t('groups.group')} htmlFor="action-group">
            <select
              id="action-group"
              className="df-input"
              value={actionGroupId}
              onChange={(e) => setActionGroupId(e.target.value)}
            >
              {groups.map((group) => (
                <option key={group.id} value={group.id}>
                  {group.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label={t('groups.action')} htmlFor="group-action">
            <select
              id="group-action"
              className="df-input"
              value={action}
              onChange={(e) => setAction(e.target.value)}
            >
              <option value="send_sms">{t('groups.actionSendSms')}</option>
              <option value="install_update">{t('groups.actionOta')}</option>
              {CONTROL_ACTIONS.map((a) => (
                <option key={a} value={a}>
                  {t(`groups.actions.${a}`)}
                </option>
              ))}
            </select>
          </Field>
        </div>

        {action === 'send_sms' ? (
          <div className="toolbar">
            <Field label={t('groups.to')} htmlFor="group-to">
              <TextInput id="group-to" value={to} onChange={(e) => setTo(e.target.value)} />
            </Field>
            <Field label={t('groups.text')} htmlFor="group-text">
              <TextInput id="group-text" value={text} onChange={(e) => setText(e.target.value)} />
            </Field>
          </div>
        ) : null}
        {action === 'install_update' ? (
          <Field label={t('groups.release')} htmlFor="group-release">
            <select
              id="group-release"
              className="df-input"
              value={releaseId}
              onChange={(e) => setReleaseId(e.target.value)}
            >
              <option value="">{t('groups.latestRelease')}</option>
              {releases.map((release) => (
                <option key={release.id} value={release.id}>
                  {release.version} {release.is_active ? '' : `(${t('detail.otaStopped')})`}
                </option>
              ))}
            </select>
          </Field>
        ) : null}
        {action === 'set_passcode' ? (
          <Field label={t('groups.passcode')} htmlFor="group-passcode">
            <TextInput
              id="group-passcode"
              value={passcode}
              onChange={(e) => setPasscode(e.target.value)}
            />
          </Field>
        ) : null}
        {action === 'set_dialer_code' ? (
          <Field label={t('groups.dialerCode')} htmlFor="group-dialer">
            <TextInput
              id="group-dialer"
              value={dialerCode}
              onChange={(e) => setDialerCode(e.target.value)}
            />
          </Field>
        ) : null}

        <div className="toolbar" style={{ marginTop: 12 }}>
          <Button
            type="button"
            disabled={busy || !actionGroupId}
            onClick={() => void onRunAction()}
          >
            {busy ? t('groups.running') : t('groups.run')}
          </Button>
        </div>
      </section>
    </div>
  )
}
