import type { ButtonHTMLAttributes, InputHTMLAttributes, ReactNode } from 'react'

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger'
  size?: 'sm' | 'md'
  loading?: boolean
}

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  className = '',
  children,
  disabled,
  ...props
}: ButtonProps) {
  const classes = [
    'df-btn',
    `df-btn-${variant}`,
    size === 'sm' ? 'df-btn-sm' : '',
    className,
  ]
    .filter(Boolean)
    .join(' ')

  return (
    <button
      className={classes}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading ? <span className="df-spinner" aria-hidden="true" /> : null}
      {children}
    </button>
  )
}

type FieldProps = {
  label: string
  children: ReactNode
  htmlFor?: string
}

export function Field({ label, children, htmlFor }: FieldProps) {
  return (
    <label className="df-field" htmlFor={htmlFor}>
      <span className="df-field-label">{label}</span>
      {children}
    </label>
  )
}

export function TextInput(props: InputHTMLAttributes<HTMLInputElement>) {
  return <input className="df-input" {...props} />
}
