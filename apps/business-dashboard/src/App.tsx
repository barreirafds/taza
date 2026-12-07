import { useState, type FormEvent } from "react"
import { Link, NavLink, Navigate, Route, Routes, useNavigate } from "react-router-dom"
import { api } from "@taza/ui/api"
import { Button, ErrorNote, Field, SuccessNote, ThemeToggle, Wordmark, inputClass } from "@taza/ui/components"
import { useAuth } from "./session"
import { AnalyticsPage, CampaignsPage, EmployeesPage, LocationsPage } from "./growth"
import { CustomerPage, CustomersPage, DesignerPage, ProgramsPage, RewardsPage, TransactionsPage } from "./loyalty"
import { HelpPage, MockCheckoutPage, SettingsPage, SubscriptionPage } from "./account"
import { OverviewPage } from "./overview"

const links = [
  ["/", "Overview"],
  ["/programs", "Loyalty Programs"],
  ["/designer", "Card Designer"],
  ["/customers", "Customers"],
  ["/rewards", "Rewards"],
  ["/transactions", "Transactions"],
  ["/campaigns", "Campaigns"],
  ["/analytics", "Analytics"],
  ["/employees", "Employees"],
  ["/locations", "Locations"],
  ["/subscription", "Subscription"],
  ["/settings", "Settings"],
  ["/help", "Help Center"],
] as const

export function App() {
  const { session } = useAuth()
  return (
    <Routes>
      <Route path="/login" element={session ? <Navigate to="/" replace /> : <Login />} />
      <Route path="/register" element={session ? <Navigate to="/" replace /> : <Register />} />
      <Route path="/forgot" element={<Forgot />} />
      <Route path="/reset" element={<Reset />} />
      <Route path="/subscription/mock-checkout" element={session ? <Shell><MockCheckoutPage /></Shell> : <Navigate to="/login" replace />} />
      <Route path="/*" element={session ? <Shell><Pages /></Shell> : <Navigate to="/login" replace />} />
    </Routes>
  )
}

function Pages() {
  return (
    <Routes>
      <Route path="/" element={<OverviewPage />} />
      <Route path="/programs" element={<ProgramsPage />} />
      <Route path="/designer" element={<DesignerPage />} />
      <Route path="/customers" element={<CustomersPage />} />
      <Route path="/customers/:id" element={<CustomerPage />} />
      <Route path="/rewards" element={<RewardsPage />} />
      <Route path="/transactions" element={<TransactionsPage />} />
      <Route path="/campaigns" element={<CampaignsPage />} />
      <Route path="/analytics" element={<AnalyticsPage />} />
      <Route path="/employees" element={<EmployeesPage />} />
      <Route path="/locations" element={<LocationsPage />} />
      <Route path="/subscription" element={<SubscriptionPage />} />
      <Route path="/settings" element={<SettingsPage />} />
      <Route path="/help" element={<HelpPage />} />
    </Routes>
  )
}

function Shell({ children }: { children: React.ReactNode }) {
  const { session, setSession } = useAuth()
  const [open, setOpen] = useState(false)
  if (!session) return null
  const membership = session.memberships.find((item) => item.businessId === session.businessId) ?? session.memberships[0]
  return (
    <div className="min-h-screen lg:grid lg:grid-cols-[260px_1fr]">
      <aside className={`${open ? "block" : "hidden"} border-b border-line bg-white lg:block lg:border-b-0 lg:border-r dark:border-white/10 dark:bg-pine-dark`}>
        <div className="flex items-center justify-between px-5 py-5">
          <Wordmark />
        </div>
        {session.memberships.length > 1 ? (
          <label className="block px-4 pb-3 text-xs text-muted">
            Business
            <select className={`${inputClass} mt-1`} value={session.businessId ?? ""} onChange={(event) => setSession(session, event.target.value)}>
              {session.memberships.map((item) => <option key={item.businessId} value={item.businessId}>{item.businessName}</option>)}
            </select>
          </label>
        ) : null}
        <nav className="space-y-1 px-3 pb-6">
          {links.map(([to, label]) => (
            <NavLink key={to} to={to} end={to === "/"} onClick={() => setOpen(false)} className={({ isActive }) => `block rounded-lg px-3 py-2 text-sm ${isActive ? "bg-pine text-white" : "text-muted hover:bg-mist dark:hover:bg-white/5"}`}>
              {label}
            </NavLink>
          ))}
        </nav>
      </aside>
      <div>
        <header className="flex items-center justify-between gap-3 border-b border-line bg-white/80 px-4 py-3 backdrop-blur dark:border-white/10 dark:bg-pine-dark/80 lg:px-8">
          <button className="rounded-lg border border-line px-3 py-2 text-sm lg:hidden dark:border-white/10" onClick={() => setOpen((value) => !value)} type="button">Menu</button>
          <div className="min-w-0">
            <p className="truncate text-sm font-medium">{membership?.businessName}</p>
            <p className="text-xs text-muted">{membership?.role.replaceAll("_", " ").toLowerCase()}</p>
          </div>
          <div className="flex items-center gap-2">
            <ThemeToggle />
            <Button variant="secondary" onClick={() => setSession(null)}>Sign out</Button>
          </div>
        </header>
        <main className="mx-auto max-w-6xl space-y-6 px-4 py-6 lg:px-8">{children}</main>
      </div>
    </div>
  )
}

function AuthCard({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="grid min-h-screen place-items-center px-4 py-10">
      <div className="w-full max-w-md space-y-6">
        <Wordmark />
        <div className="rounded-2xl border border-line bg-white p-6 shadow-card dark:border-white/10 dark:bg-[#16362f]">
          <h1 className="text-2xl text-ink dark:text-paper">{title}</h1>
          <div className="mt-5">{children}</div>
        </div>
      </div>
    </div>
  )
}

function Login() {
  const { setSession } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setPending(true)
    setError(null)
    try {
      const result = await api<Parameters<typeof setSession>[0] & object>("/api/v1/auth/login", {
        method: "POST",
        body: JSON.stringify({ email: form.get("email"), password: form.get("password") }),
      })
      if (!result || !("accessToken" in result)) throw new Error("Sign-in did not return a session")
      setSession(result)
      navigate("/")
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Sign-in failed")
    } finally {
      setPending(false)
    }
  }
  return (
    <AuthCard title="Sign in">
      <form className="space-y-4" onSubmit={submit}>
        {error ? <ErrorNote message={error} /> : null}
        <Field label="Email"><input className={inputClass} name="email" type="email" required autoComplete="username" /></Field>
        <Field label="Password"><input className={inputClass} name="password" type="password" required autoComplete="current-password" /></Field>
        <Button className="w-full" disabled={pending}>{pending ? "Signing in" : "Sign in"}</Button>
      </form>
      <p className="mt-4 text-sm text-muted"><Link className="text-pine underline dark:text-paper" to="/forgot">Forgot password</Link> · <Link className="text-pine underline dark:text-paper" to="/register">Start a trial</Link></p>
      {import.meta.env.DEV ? <p className="mt-4 text-xs text-muted">Local seed: owner@crocante.dev / TazaDev123! and staff@crocante.dev with the same password.</p> : null}
    </AuthCard>
  )
}

function Register() {
  const { setSession } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setError(null)
    try {
      const result = await api<Parameters<typeof setSession>[0] & object>("/api/v1/auth/register", {
        method: "POST",
        body: JSON.stringify({
          fullName: form.get("fullName"),
          email: form.get("email"),
          password: form.get("password"),
          businessName: form.get("businessName"),
          timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || "Europe/Berlin",
          country: "DE",
          planCode: form.get("planCode"),
        }),
      })
      if (!result || !("accessToken" in result)) throw new Error("Registration did not return a session")
      setSession(result)
      navigate("/")
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Registration failed")
    }
  }
  return (
    <AuthCard title="Start a 14-day trial">
      <form className="space-y-4" onSubmit={submit}>
        {error ? <ErrorNote message={error} /> : null}
        <Field label="Your name"><input className={inputClass} name="fullName" required /></Field>
        <Field label="Business name"><input className={inputClass} name="businessName" required /></Field>
        <Field label="Email"><input className={inputClass} name="email" type="email" required /></Field>
        <Field label="Password" hint="At least 10 characters, with a letter and a number."><input className={inputClass} name="password" type="password" required minLength={10} /></Field>
        <Field label="Trial plan">
          <select className={inputClass} name="planCode" defaultValue="ESSENTIAL">
            <option value="ESSENTIAL">Essential</option>
            <option value="PRO">Pro</option>
            <option value="BUSINESS">Business</option>
          </select>
        </Field>
        <Button className="w-full">Create business</Button>
      </form>
      <p className="mt-4 text-sm text-muted">A trial does not charge a card. Billing starts only after Stripe Checkout confirms payment. <Link className="underline" to="/login">Sign in</Link></p>
    </AuthCard>
  )
}

function Forgot() {
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await api("/api/v1/auth/forgot-password", { method: "POST", body: JSON.stringify({ email: form.get("email") }) })
      setDone(true)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not send the reset")
    }
  }
  return (
    <AuthCard title="Reset password">
      {done ? <SuccessNote message="If an account exists for that email, a reset link is on its way. The link is not shown in the page." /> : (
        <form className="space-y-4" onSubmit={submit}>
          {error ? <ErrorNote message={error} /> : null}
          <Field label="Email"><input className={inputClass} name="email" type="email" required /></Field>
          <Button className="w-full">Send reset link</Button>
        </form>
      )}
    </AuthCard>
  )
}

function Reset() {
  const token = new URLSearchParams(window.location.search).get("token") ?? ""
  const [done, setDone] = useState(false)
  const [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await api("/api/v1/auth/reset-password", { method: "POST", body: JSON.stringify({ token, password: form.get("password") }) })
      setDone(true)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Reset failed")
    }
  }
  return (
    <AuthCard title="Choose a new password">
      {done ? <SuccessNote message="Password updated. You can sign in." /> : (
        <form className="space-y-4" onSubmit={submit}>
          {error ? <ErrorNote message={error} /> : null}
          {!token ? <ErrorNote message="This reset link is missing a token." /> : null}
          <Field label="New password" hint="At least 10 characters, with a letter and a number."><input className={inputClass} name="password" type="password" required /></Field>
          <Button className="w-full" disabled={!token}>Update password</Button>
        </form>
      )}
    </AuthCard>
  )
}
