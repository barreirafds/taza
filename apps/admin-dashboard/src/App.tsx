import { useCallback, useEffect, useState, type FormEvent } from "react"
import { Link, NavLink, Navigate, Route, Routes, useNavigate, useParams } from "react-router-dom"
import { api, authed, type AuthResult } from "@taza/ui/api"
import { Badge, Button, Card, Empty, ErrorNote, Field, Skeleton, SuccessNote, ThemeToggle, Wordmark, inputClass } from "@taza/ui/components"
import { money, percent, when } from "@taza/ui/format"

const KEY = "taza-admin-session"

function read() {
  const raw = localStorage.getItem(KEY)
  return raw ? JSON.parse(raw) as AuthResult : null
}

export function App() {
  const [session, setSession] = useState<AuthResult | null>(read)
  const save = useCallback((next: AuthResult | null) => {
    if (!next) localStorage.removeItem(KEY)
    else localStorage.setItem(KEY, JSON.stringify(next))
    setSession(next)
  }, [])
  if (!session) return <Login onSuccess={save} />
  return (
    <div className="min-h-screen lg:grid lg:grid-cols-[240px_1fr]">
      <aside className="border-b border-line bg-white p-4 dark:border-white/10 dark:bg-pine-dark lg:border-b-0 lg:border-r">
        <Wordmark />
        <nav className="mt-6 flex gap-2 overflow-x-auto text-sm lg:block lg:space-y-1">
          {[["/", "Overview"], ["/businesses", "Businesses"], ["/subscriptions", "Subscriptions"], ["/plans", "Plans"], ["/events", "Billing events"], ["/audit", "Audit"], ["/support", "Support"], ["/wallet", "Wallet logs"]].map(([to, label]) => (
            <NavLink key={to} to={to} end={to === "/"} className={({ isActive }) => `block rounded-lg px-3 py-2 ${isActive ? "bg-pine text-white" : "text-muted"}`}>{label}</NavLink>
          ))}
        </nav>
      </aside>
      <div>
        <header className="flex items-center justify-between border-b border-line px-4 py-3 dark:border-white/10">
          <p className="text-sm">{session.user.email}</p>
          <div className="flex gap-2"><ThemeToggle /><Button variant="secondary" onClick={() => save(null)}>Sign out</Button></div>
        </header>
        <main className="mx-auto max-w-6xl space-y-5 px-4 py-6">
          <Routes>
            <Route path="/" element={<Overview session={session} save={save} />} />
            <Route path="/businesses" element={<Businesses session={session} save={save} />} />
            <Route path="/businesses/:id" element={<Business session={session} save={save} />} />
            <Route path="/subscriptions" element={<Table title="Subscriptions" path="/api/v1/admin/subscriptions" session={session} save={save} columns={["status", "providerStatus", "renewalPaymentOutstanding", "manualOverrideUntil"]} />} />
            <Route path="/plans" element={<Plans session={session} save={save} />} />
            <Route path="/events" element={<Table title="Billing events" path="/api/v1/admin/billing-events" session={session} save={save} columns={["eventType", "status", "stripeEventId", "createdAt"]} />} />
            <Route path="/audit" element={<Table title="Audit logs" path="/api/v1/admin/audit-logs" session={session} save={save} columns={["action", "entityType", "createdAt"]} />} />
            <Route path="/support" element={<Table title="Support cases" path="/api/v1/admin/support-cases" session={session} save={save} columns={["subject", "status", "createdAt"]} />} />
            <Route path="/wallet" element={<Wallet session={session} save={save} />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </div>
  )
}

function Login({ onSuccess }: { onSuccess: (session: AuthResult) => void }) {
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      const result = await api<AuthResult>("/api/v1/auth/login", { method: "POST", body: JSON.stringify({ email: form.get("email"), password: form.get("password") }) })
      if (result.user.platformRole !== "PLATFORM_ADMIN") {
        setError("This account is not a platform administrator.")
        return
      }
      onSuccess(result)
      navigate("/")
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Sign-in failed")
    }
  }
  return (
    <div className="grid min-h-screen place-items-center px-4">
      <Card className="w-full max-w-md space-y-4 p-6">
        <Wordmark />
        <h1 className="text-2xl">Platform administration</h1>
        <form className="space-y-3" onSubmit={submit}>
          {error ? <ErrorNote message={error} /> : null}
          <Field label="Email"><input className={inputClass} name="email" type="email" required /></Field>
          <Field label="Password"><input className={inputClass} name="password" type="password" required /></Field>
          <Button className="w-full">Sign in</Button>
        </form>
        {import.meta.env.DEV ? <p className="text-xs text-muted">Local seed: admin@taza.dev / TazaDev123!</p> : null}
      </Card>
    </div>
  )
}

function useAdmin<T>(session: AuthResult, save: (next: AuthResult | null) => void, path: string) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const reload = () => authed<T>(path, session, {}, save).then((next) => { setData(next); setError(null); return next })
  useEffect(() => {
    let active = true
    setLoading(true)
    void authed<T>(path, session, {}, save)
      .then((next) => { if (active) setData(next) })
      .catch((caught: unknown) => { if (active) setError(caught instanceof Error ? caught.message : "Could not load") })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [path, session, save])
  return { data, error, loading, reload }
}

function Overview({ session, save }: { session: AuthResult; save: (next: AuthResult | null) => void }) {
  const view = useAdmin<Record<string, string | number>>(session, save, "/api/v1/admin/overview")
  if (view.loading) return <Skeleton />
  if (view.error || !view.data) return <ErrorNote message={view.error || "Overview failed"} />
  const data = view.data
  const cards = [
    ["MRR", money(Number(data.mrrMinor), String(data.currency))],
    ["ARR", money(Number(data.arrMinor), String(data.currency))],
    ["Active merchants", String(data.activeMerchants)],
    ["Trials", String(data.trialing)],
    ["Trial conversion", percent(Number(data.trialConversionRate))],
    ["Canceled in 30 days", String(data.canceledLast30Days)],
    ["Failed or past due", String(data.pastDueOrFailed)],
    ["Registered businesses", String(data.merchants)],
  ]
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Platform overview</h1>
      <p className="text-sm text-muted">{String(data.source)}</p>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {cards.map(([label, value]) => <Card key={label} className="p-4"><p className="text-xs text-muted">{label}</p><p className="mt-2 font-display text-2xl">{value}</p></Card>)}
      </div>
    </div>
  )
}

function Businesses({ session, save }: { session: AuthResult; save: (next: AuthResult | null) => void }) {
  const view = useAdmin<{ id: string; name: string; slug: string; status: string }[]>(session, save, "/api/v1/admin/businesses")
  if (view.loading) return <Skeleton />
  if (!view.data?.length) return <Empty title="No businesses" body="Registered merchants appear here." />
  return (
    <div className="space-y-2">
      <h1 className="text-3xl">Businesses</h1>
      {view.data.map((business) => <Card key={business.id} className="p-4"><Link className="font-medium underline" to={`/businesses/${business.id}`}>{business.name}</Link><p className="text-xs text-muted">{business.slug} · {business.status}</p></Card>)}
    </div>
  )
}

function Business({ session, save }: { session: AuthResult; save: (next: AuthResult | null) => void }) {
  const { id = "" } = useParams()
  const view = useAdmin<{ business: { name: string; slug: string }; subscription: { status?: string; providerStatus?: string; manualOverrideUntil?: string; manualOverrideReason?: string } }>(session, save, `/api/v1/admin/businesses/${id}`)
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  if (view.loading) return <Skeleton />
  if (view.error || !view.data) return <ErrorNote message={view.error || "Not found"} />
  const until = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString().slice(0, 16)
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">{view.data.business.name}</h1>
      <p className="text-sm text-muted">Stripe status {view.data.subscription.status || "none"} / {view.data.subscription.providerStatus || "none"}. A manual override is shown separately and never replaces the Stripe status.</p>
      {view.data.subscription.manualOverrideUntil ? <Badge tone="warn">Override until {when(view.data.subscription.manualOverrideUntil)} · {view.data.subscription.manualOverrideReason}</Badge> : null}
      <Card className="space-y-3 p-5">
        <h2 className="text-lg">Temporary plan override</h2>
        <p className="text-sm text-muted">Permission controlled, at most 30 days, and written to the audit log.</p>
        <form className="grid gap-3 md:grid-cols-3" onSubmit={(event) => {
          event.preventDefault()
          const form = new FormData(event.currentTarget)
          void authed(`/api/v1/admin/businesses/${id}/override`, session, { method: "POST", body: JSON.stringify({ planCode: form.get("planCode"), until: new Date(String(form.get("until"))).toISOString(), reason: form.get("reason") }) }, save)
            .then(() => { setNotice("Override recorded."); setError(null); return view.reload() })
            .catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Override failed"))
        }}>
          <Field label="Plan"><select className={inputClass} name="planCode" defaultValue="PRO"><option>ESSENTIAL</option><option>PRO</option><option>BUSINESS</option></select></Field>
          <Field label="Until"><input className={inputClass} name="until" type="datetime-local" defaultValue={until} required /></Field>
          <Field label="Reason"><input className={inputClass} name="reason" required /></Field>
          <Button>Grant override</Button>
        </form>
        <Button variant="secondary" onClick={() => { void authed(`/api/v1/admin/businesses/${id}/override`, session, { method: "DELETE" }, save).then(() => view.reload()) }}>Clear override</Button>
        {notice ? <SuccessNote message={notice} /> : null}
        {error ? <ErrorNote message={error} /> : null}
      </Card>
    </div>
  )
}

function Plans({ session, save }: { session: AuthResult; save: (next: AuthResult | null) => void }) {
  const view = useAdmin<{ code: string; name: string; monthlyPriceMinor: number; yearlyPriceMinor: number; active: boolean }[]>(session, save, "/api/v1/admin/plans")
  if (view.loading) return <Skeleton />
  return (
    <div className="space-y-3">
      <h1 className="text-3xl">Plans</h1>
      <p className="text-sm text-muted">Entitlements are stored in plan_features and plan_limits. Changing them in the database changes access. Unimplemented features stay blocked.</p>
      {view.data?.map((plan) => <Card key={plan.code} className="p-4"><h2 className="text-lg">{plan.name}</h2><p className="text-sm text-muted">{money(plan.monthlyPriceMinor)} / month · {money(plan.yearlyPriceMinor)} / year · {plan.active ? "active" : "inactive"}</p></Card>)}
    </div>
  )
}

function Table({ title, path, session, save, columns }: { title: string; path: string; session: AuthResult; save: (next: AuthResult | null) => void; columns: string[] }) {
  const view = useAdmin<Record<string, unknown>[]>(session, save, path)
  if (view.loading) return <Skeleton />
  if (view.error) return <ErrorNote message={view.error} />
  if (!view.data?.length) return <Empty title={`No ${title.toLowerCase()}`} body="Nothing is stored yet." />
  return (
    <div>
      <h1 className="mb-4 text-3xl">{title}</h1>
      <div className="overflow-x-auto rounded-2xl border border-line bg-white dark:border-white/10 dark:bg-[#16362f]">
        <table className="w-full text-left text-sm">
          <thead><tr>{columns.map((column) => <th key={column} className="px-3 py-2 text-muted">{column}</th>)}</tr></thead>
          <tbody>
            {view.data.slice(0, 100).map((row, index) => <tr key={index} className="border-t border-line dark:border-white/10">{columns.map((column) => <td key={column} className="px-3 py-2">{formatCell(row[column])}</td>)}</tr>)}
          </tbody>
        </table>
      </div>
    </div>
  )
}

function formatCell(value: unknown) {
  if (value == null) return "—"
  if (typeof value === "boolean") return value ? "yes" : "no"
  return String(value)
}

function Wallet({ session, save }: { session: AuthResult; save: (next: AuthResult | null) => void }) {
  const view = useAdmin<{ note: string }>(session, save, "/api/v1/admin/wallet-logs")
  return <Card className="p-5"><h1 className="text-2xl">Wallet synchronization</h1><p className="mt-2 text-sm text-muted">{view.data?.note || view.error || "Loading"}</p><p className="mt-3 text-sm text-muted">Per-card sync rows are written when a pass update is attempted. A failed sync does not reverse a stamp.</p></Card>
}
