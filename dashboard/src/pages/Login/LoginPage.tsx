import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import { login, register } from '../../shared/api/auth'
import { ApiError } from '../../shared/api/client'
import { Button, Field, TextInput } from '../../shared/ui/Form'
import { BrandMark } from '../../shared/ui/BrandMark'
import { IconActivity, IconRouting, IconShield } from '../../shared/ui/Icons'
import { useAuthStore } from '../../features/auth/authStore'
import type { ThemeMode } from '../../shared/lib/types'

function resolveTheme(theme: ThemeMode): 'light' | 'dark' {
  if (theme === 'system') {
    return window.matchMedia('(prefers-color-scheme: dark)').matches
      ? 'dark'
      : 'light'
  }
  return theme
}

export function LoginPage() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const accessToken = useAuthStore((s) => s.accessToken)
  const locale = useAuthStore((s) => s.locale)
  const theme = useAuthStore((s) => s.theme)
  const setSession = useAuthStore((s) => s.setSession)
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [name, setName] = useState('')
  const [tenantName, setTenantName] = useState('')
  const [tenantSlug, setTenantSlug] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  const nextPath = (() => {
    const raw = searchParams.get('next') || '/'
    return raw.startsWith('/') && !raw.startsWith('//') ? raw : '/'
  })()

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

  if (accessToken) {
    return <Navigate to={nextPath} replace />
  }

  async function onSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      const result =
        mode === 'login'
          ? await login({ email, password, tenant_slug: tenantSlug || undefined })
          : await register({
              email,
              password,
              name,
              tenant_name: tenantName,
              tenant_slug: tenantSlug || undefined,
              locale: 'en',
            })
      setSession({
        access: result.access,
        refresh: result.refresh,
        user: result.user,
        tenant: result.tenant,
        role: result.role,
      })
      navigate(nextPath, { replace: true })
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError(t('auth.error'))
      }
    } finally {
      setLoading(false)
    }
  }

  const features = [
    {
      Icon: IconActivity,
      title: t('auth.featureRealtimeTitle'),
      body: t('auth.featureRealtimeBody'),
    },
    {
      Icon: IconRouting,
      title: t('auth.featureRoutingTitle'),
      body: t('auth.featureRoutingBody'),
    },
    {
      Icon: IconShield,
      title: t('auth.featureControlTitle'),
      body: t('auth.featureControlBody'),
    },
  ]

  return (
    <main className="auth-page">
      <div className="auth-shell">
        <section className="auth-hero">
          <div className="auth-logo">
            <span className="auth-logo-mark" aria-hidden="true">
              <BrandMark size={22} />
            </span>
            <span>{t('app.name')}</span>
          </div>
          <span className="auth-eyebrow">{t('auth.heroEyebrow')}</span>
          <p className="auth-hero-title">{t('auth.heroTitle')}</p>
          <p className="auth-hero-sub">{t('auth.heroSubtitle')}</p>
          <ul className="auth-features">
            {features.map(({ Icon, title, body }) => (
              <li key={title} className="auth-feature">
                <span className="auth-feature-icon" aria-hidden="true">
                  <Icon size={18} />
                </span>
                <div>
                  <strong>{title}</strong>
                  <span>{body}</span>
                </div>
              </li>
            ))}
          </ul>
          <div className="auth-hero-foot">{t('app.tagline')}</div>
        </section>

        <section className="auth-panel">
          <div className="auth-card">
            <div className="auth-card-head">
              <div className="brand">{t('app.name')}</div>
              <h1>{mode === 'login' ? t('auth.loginTitle') : t('auth.registerTitle')}</h1>
              <p className="auth-subtitle">
                {mode === 'login' ? t('auth.loginSubtitle') : t('auth.registerSubtitle')}
              </p>
            </div>
            {error ? (
              <div className="auth-error" role="alert">
                {error}
              </div>
            ) : null}
            <form className="auth-form" onSubmit={onSubmit}>
              {mode === 'register' ? (
                <>
                  <Field label={t('auth.name')} htmlFor="name">
                    <TextInput
                      id="name"
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      autoComplete="name"
                    />
                  </Field>
                  <Field label={t('auth.tenantName')} htmlFor="tenantName">
                    <TextInput
                      id="tenantName"
                      value={tenantName}
                      onChange={(e) => setTenantName(e.target.value)}
                      required
                    />
                  </Field>
                </>
              ) : null}
              <Field label={t('auth.email')} htmlFor="email">
                <TextInput
                  id="email"
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  required
                  autoComplete="email"
                />
              </Field>
              <Field label={t('auth.password')} htmlFor="password">
                <TextInput
                  id="password"
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  minLength={8}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
                />
              </Field>
              <Field label={t('auth.tenantSlug')} htmlFor="tenantSlug">
                <TextInput
                  id="tenantSlug"
                  value={tenantSlug}
                  onChange={(e) => setTenantSlug(e.target.value)}
                />
              </Field>
              <Button type="submit" loading={loading} disabled={loading}>
                {loading
                  ? mode === 'login'
                    ? t('auth.signingIn')
                    : t('auth.creatingAccount')
                  : mode === 'login'
                    ? t('auth.submitLogin')
                    : t('auth.submitRegister')}
              </Button>
            </form>
            <div className="auth-switch-row">
              <span>{mode === 'login' ? t('auth.noAccount') : t('auth.haveAccount')}</span>
              <button
                type="button"
                className="auth-switch"
                onClick={() => {
                  setMode((m) => (m === 'login' ? 'register' : 'login'))
                  setError(null)
                }}
              >
                {mode === 'login' ? t('auth.switchToRegister') : t('auth.switchToLogin')}
              </button>
            </div>
          </div>
        </section>
      </div>
    </main>
  )
}
