import { useEffect, useState, type ButtonHTMLAttributes, type ReactNode } from "react"

/** Temporary emblem until the approved TAZA logo file is supplied. Do not treat this as the final mark. */
export function Mark({ className = "h-9 w-9" }: { className?: string }) {
  return (
    <svg viewBox="0 0 64 64" className={className} role="img" aria-label="TAZA">
      <rect width="64" height="64" rx="16" fill="#183D35" />
      <path d="M16 44V20h9.2c6 0 9.6 3.2 9.6 8.2 0 3.5-1.8 6.2-4.8 7.3L36.6 44h-7l-5.2-7.2H22.4V44H16Zm6.4-12.6h2.8c2.5 0 4-1.3 4-3.2s-1.5-3.2-4-3.2h-2.8v6.4Z" fill="#F7F9F8" />
      <circle cx="48" cy="22" r="4.2" fill="#46252F" />
      <circle cx="48" cy="35" r="4.2" fill="#14283F" />
    </svg>
  )
}

export function Wordmark() {
  return (
    <span className="flex items-center gap-2.5">
      <Mark />
      <span>
        <span className="block font-display text-lg font-semibold tracking-[0.16em] text-ink dark:text-paper">TAZA</span>
        <span className="block text-[10px] uppercase tracking-[0.18em] text-muted">The future of loyalty</span>
      </span>
    </span>
  )
}

export function Button({ variant = "primary", className = "", ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: "primary" | "secondary" | "ghost" | "danger" }) {
  const styles = {
    primary: "bg-pine text-white hover:bg-pine-dark",
    secondary: "border border-line bg-white text-ink hover:bg-mist dark:border-white/10 dark:bg-white/5 dark:text-paper",
    ghost: "text-pine hover:bg-mist dark:text-paper dark:hover:bg-white/5",
    danger: "bg-bordeaux text-white hover:opacity-90",
  }[variant]
  return <button className={`inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${className}`} {...props} />
}

export function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <label className="block space-y-1.5 text-sm">
      <span className="font-medium text-ink dark:text-paper">{label}</span>
      {children}
      {hint ? <span className="block text-xs text-muted">{hint}</span> : null}
    </label>
  )
}

export const inputClass = "w-full rounded-lg border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none ring-pine/30 placeholder:text-sage focus:ring-2 dark:border-white/10 dark:bg-pine-dark dark:text-paper"

export function Card({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`rounded-2xl border border-line bg-white shadow-card dark:border-white/10 dark:bg-[#16362f] ${className}`}>{children}</section>
}

export function Badge({ children, tone = "neutral" }: { children: ReactNode; tone?: "neutral" | "good" | "warn" | "locked" }) {
  const styles = {
    neutral: "bg-mist text-muted",
    good: "bg-pine/10 text-pine dark:bg-white/10 dark:text-paper",
    warn: "bg-[#f4e8df] text-bordeaux",
    locked: "bg-midnight/10 text-midnight dark:bg-white/10 dark:text-paper",
  }[tone]
  return <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-medium ${styles}`}>{children}</span>
}

export function Empty({ title, body }: { title: string; body: string }) {
  return (
    <div className="rounded-2xl border border-dashed border-line px-6 py-12 text-center dark:border-white/15">
      <p className="font-display text-lg text-ink dark:text-paper">{title}</p>
      <p className="mx-auto mt-2 max-w-md text-sm text-muted">{body}</p>
    </div>
  )
}

export function ErrorNote({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="rounded-xl border border-bordeaux/30 bg-[#f8f1f3] px-4 py-3 text-sm text-bordeaux" role="alert">
      <p>{message}</p>
      {onRetry ? <button className="mt-2 underline" onClick={onRetry}>Try again</button> : null}
    </div>
  )
}

export function SuccessNote({ message }: { message: string }) {
  return <div className="rounded-xl border border-pine/20 bg-pine/5 px-4 py-3 text-sm text-pine dark:text-paper" role="status">{message}</div>
}

export function Skeleton({ className = "h-24" }: { className?: string }) {
  return <div className={`animate-pulse rounded-2xl bg-mist dark:bg-white/10 ${className}`} />
}

export function ThemeToggle() {
  const [dark, setDark] = useState(() => document.documentElement.classList.contains("dark"))
  useEffect(() => {
    document.documentElement.classList.toggle("dark", dark)
    localStorage.setItem("taza-theme", dark ? "dark" : "light")
  }, [dark])
  return (
    <button className="rounded-lg border border-line px-3 py-2 text-xs text-muted dark:border-white/10" onClick={() => setDark((value) => !value)} type="button">
      {dark ? "Light theme" : "Dark theme"}
    </button>
  )
}

export function applyStoredTheme() {
  const stored = localStorage.getItem("taza-theme")
  const dark = stored ? stored === "dark" : window.matchMedia("(prefers-color-scheme: dark)").matches
  document.documentElement.classList.toggle("dark", dark)
}

export function UpgradeNote({ reason, requiredPlan, message }: { reason?: string; requiredPlan?: string | null; message?: string }) {
  const coming = reason === "NOT_IMPLEMENTED"
  return (
    <div className="rounded-xl border border-line bg-paper px-4 py-3 text-sm dark:border-white/10 dark:bg-pine-dark">
      <p className="font-medium text-ink dark:text-paper">{coming ? "Coming soon" : `Requires ${requiredPlan || "a higher plan"}`}</p>
      <p className="mt-1 text-muted">{message || (coming ? "This feature is not available yet, even on plans that include it commercially." : "Upgrade to use this feature. Your current data stays in place.")}</p>
    </div>
  )
}
