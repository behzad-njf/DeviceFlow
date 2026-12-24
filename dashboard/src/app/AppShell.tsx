import { Suspense, useCallback, useEffect, useRef, useState } from 'react'
import type { ComponentType } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAuthStore } from '../features/auth/authStore'
import { useAlertStore } from '../features/alerts/alertStore'
import type { Locale, ThemeMode } from '../shared/lib/types'
import { dashboardSocket, type WsStatus } from '../shared/ws/client'
import { BrandMark } from '../shared/ui/BrandMark'
import { Button } from '../shared/ui/Form'
import {
  IconActivity,
  IconAudit,
  IconBell,
  IconBolt,
  IconBulk,
  IconBuilding,
  IconChart,
  IconClose,
  IconContacts,
  IconDevices,
  IconGauge,
  IconGroup,
  IconInbox,
  IconKey,
  IconLogout,
  IconMapPin,
  IconMenu,
  IconMessage,
  IconPlugin,
  IconProjects,
  IconQueue,
  IconRouting,
  IconTemplates,
  IconTerminal,
  IconUsers,
  IconWebhook,
} from '../shared/ui/Icons'

function resolveTheme(theme: ThemeMode): 'light' | 'dark' {
  if (theme === 'system') {
    return window.matchMedia('(prefers-color-scheme: dark)').matches
      ? 'dark'
      : 'light'
  }
  return theme
}

type NavItem = {
  to: string
  labelKey: string
  Icon: ComponentType<{ size?: number }>
  end?: boolean
}

type NavGroup = {
  labelKey: string
  items: NavItem[]
}

const NAV_GROUPS: NavGroup[] = [
  {
    labelKey: 'nav.groupMonitor',
    items: [
      { to: '/', labelKey: 'nav.overview', Icon: IconGauge, end: true },
      { to: '/live', labelKey: 'nav.live', Icon: IconActivity },
      { to: '/inbox', labelKey: 'nav.inbox', Icon: IconInbox },
      { to: '/analytics', labelKey: 'nav.analytics', Icon: IconChart },
      { to: '/map', labelKey: 'nav.map', Icon: IconMapPin },
    ],
  },
  {
    labelKey: 'nav.groupFleet',
    items: [
      { to: '/devices', labelKey: 'nav.devices', Icon: IconDevices },
      { to: '/groups', labelKey: 'nav.groups', Icon: IconGroup },
      { to: '/queues', labelKey: 'nav.queues', Icon: IconQueue },
      { to: '/messages', labelKey: 'nav.messages', Icon: IconMessage },
      { to: '/bulk', labelKey: 'nav.bulk', Icon: IconBulk },
      { to: '/contacts', labelKey: 'nav.contacts', Icon: IconContacts },
      { to: '/projects', labelKey: 'nav.projects', Icon: IconProjects },
      { to: '/routing', labelKey: 'nav.routing', Icon: IconRouting },
    ],
  },
  {
    labelKey: 'nav.groupPlatform',
    items: [
      { to: '/api-keys', labelKey: 'nav.apiKeys', Icon: IconKey },
      { to: '/webhooks', labelKey: 'nav.webhooks', Icon: IconWebhook },
      { to: '/automations', labelKey: 'nav.automations', Icon: IconBolt },
      { to: '/plugins', labelKey: 'nav.plugins', Icon: IconPlugin },
      { to: '/notifications', labelKey: 'nav.notifications', Icon: IconBell },
      { to: '/templates', labelKey: 'nav.templates', Icon: IconTemplates },
      { to: '/playground', labelKey: 'nav.playground', Icon: IconTerminal },
    ],
  },
  {
    labelKey: 'nav.groupAdmin',
    items: [
      { to: '/users', labelKey: 'nav.users', Icon: IconUsers },
      { to: '/audit', labelKey: 'nav.audit', Icon: IconAudit },
    ],
  },
]

export function AppShell() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const location = useLocation()
  const user = useAuthStore((s) => s.user)
  const tenant = useAuthStore((s) => s.tenant)
  const role = useAuthStore((s) => s.role)
  const accessToken = useAuthStore((s) => s.accessToken)
  const locale = useAuthStore((s) => s.locale)
  const theme = useAuthStore((s) => s.theme)
  const setLocale = useAuthStore((s) => s.setLocale)
  const setTheme = useAuthStore((s) => s.setTheme)
  const logout = useAuthStore((s) => s.logout)
  const alerts = useAlertStore((s) => s.alerts)
  const pushAlert = useAlertStore((s) => s.push)
  const dismiss = useAlertStore((s) => s.dismiss)
  const [wsStatus, setWsStatus] = useState<WsStatus>('disconnected')
  const [mobileOpen, setMobileOpen] = useState(false)
  const [isMobile, setIsMobile] = useState(
    () => typeof window !== 'undefined' && window.matchMedia('(max-width: 960px)').matches,
  )
  const menuButtonRef = useRef<HTMLButtonElement | null>(null)
  const closeButtonRef = useRef<HTMLButtonElement | null>(null)

  useEffect(() => {
    void i18n.changeLanguage(locale)
    document.documentElement.lang = locale
    document.documentElement.dir = locale === 'fa' ? 'rtl' : 'ltr'
  }, [locale, i18n])

  useEffect(() => {
    const applied = resolveTheme(theme)
    document.documentElement.setAttribute('data-theme', applied)
    if (theme !== 'system') return
    const mq = window.matchMedia('(prefers-color-scheme: dark)')
    const onChange = () => {
      document.documentElement.setAttribute(
        'data-theme',
        mq.matches ? 'dark' : 'light',
      )
    }
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [theme])

  useEffect(() => {
    const mq = window.matchMedia('(max-width: 960px)')
    const onChange = () => {
      setIsMobile(mq.matches)
      if (!mq.matches) setMobileOpen(false)
    }
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [])

  useEffect(() => {
    if (!accessToken) return
    dashboardSocket.connect(accessToken)
    const offStatus = dashboardSocket.onStatus(setWsStatus)
    const offEvent = dashboardSocket.onEvent((event) => {
      if (event.type === 'alert') {
        pushAlert({
          severity: String(event.payload?.severity || 'info'),
          title: String(event.payload?.title || 'Alert'),
          body: String(event.payload?.body || ''),
        })
      }
    })
    return () => {
      offStatus()
      offEvent()
      dashboardSocket.disconnect()
    }
  }, [accessToken, pushAlert])

  const closeMobile = useCallback(() => setMobileOpen(false), [])

  useEffect(() => {
    setMobileOpen(false)
  }, [location.pathname])

  useEffect(() => {
    if (!mobileOpen) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') closeMobile()
    }
    window.addEventListener('keydown', onKey)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const closeButton = closeButtonRef.current
    const menuButton = menuButtonRef.current
    closeButton?.focus({ preventScroll: true })
    return () => {
      window.removeEventListener('keydown', onKey)
      document.body.style.overflow = previousOverflow
      menuButton?.focus({ preventScroll: true })
    }
  }, [mobileOpen, closeMobile])

  const initials = (user?.name || user?.email || '?').trim().charAt(0).toUpperCase()

  return (
    <div className="shell">
      <a className="skip-link" href="#main-content">
        {t('common.skipToContent')}
      </a>

      <aside
        id="app-sidebar"
        className={`shell-sidebar ${mobileOpen ? 'is-open' : ''}`.trim()}
        aria-hidden={isMobile && !mobileOpen ? true : undefined}
      >
        <div className="shell-sidebar-head">
          <div className="shell-brand-row">
            <span className="shell-brand-mark" aria-hidden="true">
              <BrandMark size={22} />
            </span>
            <div className="shell-brand-text">
              <span className="shell-brand">{t('app.name')}</span>
              <span className="shell-brand-sub">{tenant?.name || t('app.tagline')}</span>
            </div>
          </div>
          <button
            ref={closeButtonRef}
            type="button"
            className="df-btn df-btn-ghost df-btn-icon sidebar-close"
            aria-label={t('nav.closeMenu')}
            onClick={closeMobile}
          >
            <IconClose size={19} />
          </button>
        </div>

        {tenant ? (
          <div className="shell-tenant-card">
            <span className="shell-tenant-icon" aria-hidden="true">
              <IconBuilding size={16} />
            </span>
            <span className="shell-tenant-text">
              <span className="shell-tenant-name">{tenant.name}</span>
              {role ? <span className="shell-tenant-role">{role}</span> : null}
            </span>
          </div>
        ) : null}

        <nav className="shell-nav" aria-label={t('nav.primary')}>
          {NAV_GROUPS.map((group) => (
            <div key={group.labelKey} className="nav-group">
              <span className="nav-group-label">{t(group.labelKey)}</span>
              {group.items.map(({ to, labelKey, Icon, end }) => (
                <NavLink key={to} to={to} end={end} onClick={closeMobile}>
                  <Icon size={18} />
                  <span>{t(labelKey)}</span>
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="shell-sidebar-foot">
          {user ? (
            <div className="shell-user">
              <span className="shell-user-avatar" aria-hidden="true">
                {initials}
              </span>
              <span className="shell-user-text">
                {user.name ? <span className="shell-user-name">{user.name}</span> : null}
                <span className="shell-user-email">{user.email}</span>
              </span>
            </div>
          ) : null}
        </div>
      </aside>

      <div
        className={`shell-backdrop ${mobileOpen ? 'is-open' : ''}`.trim()}
        aria-hidden="true"
        onClick={closeMobile}
      />

      <div className="shell-main">
        <header className="shell-topbar">
          <div className="topbar-start">
            <button
              ref={menuButtonRef}
              type="button"
              className="df-btn df-btn-ghost df-btn-icon topbar-menu-btn"
              aria-label={mobileOpen ? t('nav.closeMenu') : t('nav.openMenu')}
              aria-expanded={mobileOpen}
              aria-controls="app-sidebar"
              onClick={() => setMobileOpen((open) => !open)}
            >
              <IconMenu size={20} />
            </button>
            <span
              className={`ws-pill ws-${wsStatus}`}
              role="status"
              aria-live="polite"
              aria-label={t('ws.ariaLabel', { status: t(`ws.${wsStatus}`) })}
            >
              WS · {t(`ws.${wsStatus}`)}
            </span>
          </div>

          <div className="topbar-end">
            <label className="topbar-control">
              <span className="topbar-control-label">{t('common.language')}</span>
              <select
                className="select-inline"
                value={locale}
                aria-label={t('common.language')}
                onChange={(e) => setLocale(e.target.value as Locale)}
              >
                <option value="en">English</option>
                <option value="fa">فارسی</option>
              </select>
            </label>
            <label className="topbar-control">
              <span className="topbar-control-label">{t('common.theme')}</span>
              <select
                className="select-inline"
                value={theme}
                aria-label={t('common.theme')}
                onChange={(e) => setTheme(e.target.value as ThemeMode)}
              >
                <option value="system">{t('common.system')}</option>
                <option value="light">{t('common.light')}</option>
                <option value="dark">{t('common.dark')}</option>
              </select>
            </label>
            <Button
              type="button"
              variant="ghost"
              className="topbar-logout"
              aria-label={t('nav.logout')}
              onClick={() => {
                logout()
                navigate('/login', { replace: true })
              }}
            >
              <IconLogout size={17} />
              <span className="topbar-logout-label">{t('nav.logout')}</span>
            </Button>
          </div>
        </header>

        {alerts[0] ? (
          <div
            className={`alert-banner severity-${alerts[0].severity}`}
            role="status"
            aria-live="polite"
          >
            <div className="alert-banner-body">
              <strong>{alerts[0].title}</strong>
              <span className="alert-banner-sep" aria-hidden="true">
                —
              </span>
              <span>{alerts[0].body}</span>
            </div>
            <Button
              type="button"
              variant="ghost"
              className="df-btn-icon alert-dismiss"
              aria-label={t('common.dismiss')}
              onClick={() => dismiss(alerts[0].id)}
            >
              <IconClose size={17} />
            </Button>
          </div>
        ) : null}

        <main id="main-content" className="shell-content" tabIndex={-1}>
          <Suspense
            fallback={
              <div className="shell-loading" role="status">
                <span className="df-spinner" aria-hidden="true" />
                <span>{t('common.loadingPage')}</span>
              </div>
            }
          >
            <Outlet />
          </Suspense>
        </main>
      </div>
    </div>
  )
}
