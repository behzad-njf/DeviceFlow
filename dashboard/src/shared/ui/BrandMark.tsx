type Props = {
  size?: number
  className?: string
}

export function BrandMark({ size = 22, className = '' }: Props) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.9"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden="true"
    >
      <circle cx="5.5" cy="7" r="2" fill="currentColor" stroke="none" />
      <circle cx="18.5" cy="17" r="2" fill="currentColor" stroke="none" />
      <path d="M7.5 8.2l3.5 3.3h4a2 2 0 0 1 2 2v1.5" />
      <path d="M9 17h4.5" opacity="0.55" />
    </svg>
  )
}
