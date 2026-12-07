import { useState, type FormEvent } from "react"
import { Button, Card, Empty, ErrorNote, Field, Skeleton, SuccessNote, UpgradeNote, inputClass } from "@taza/ui/components"
import { money, percent } from "@taza/ui/format"
import { call, useLoad } from "./data"
import { useAuth } from "./session"
import type { Entitlements, Usage } from "./types"

const campaignTypes = [
  ["WELCOME_REWARD", "marketing.welcome_reward", "Welcome reward"],
  ["DOUBLE_STAMPS", "marketing.double_stamps", "Double stamps"],
  ["HAPPY_HOUR", "marketing.happy_hour", "Happy hour"],
  ["BIRTHDAY_REWARD", "marketing.birthday_rewards", "Birthday reward"],
  ["SEASONAL", "marketing.seasonal", "Seasonal campaign"],
  ["CUSTOMER_RECOVERY", "marketing.customer_recovery", "Customer recovery"],
  ["REFERRAL", "marketing.referrals", "Referral reward"],
  ["VIP", "marketing.vip", "VIP reward"],
] as const

export function CampaignsPage() {
  const { session, setSession } = useAuth()
  const campaigns = useLoad<{ id: string; name: string; campaignType: string; status: string; timesApplied: number }[]>("/api/v1/campaigns")
  const entitlements = useLoad<Entitlements>("/api/v1/billing/entitlements")
  const [type, setType] = useState("DOUBLE_STAMPS")
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  if (!session) return null
  const selected = campaignTypes.find((item) => item[0] === type) ?? campaignTypes[1]
  const decision = entitlements.data?.features.find((item) => item.feature === selected[1])
  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const rule = type === "DOUBLE_STAMPS"
      ? String(form.get("multiplier") || "2")
      : type === "HAPPY_HOUR"
        ? JSON.stringify({ days: [1, 2, 3, 4, 5], start: form.get("start"), end: form.get("end"), multiplier: Number(form.get("multiplier") || 2) })
        : null
    try {
      await call(session, setSession, "/api/v1/campaigns", { method: "POST", body: JSON.stringify({ type, name: form.get("name"), ruleJson: rule }) })
      setNotice("Campaign saved as a draft. Activate it before it can change stamps.")
      setError(null)
      await campaigns.reload()
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not create the campaign")
    }
  }
  return (
    <div className="space-y-5">
      <h1 className="text-3xl">Campaigns</h1>
      <p className="text-sm text-muted">Promotional messages are not sent from this screen. Marketing consent stays separate from enrollment.</p>
      {campaigns.loading ? <Skeleton /> : campaigns.data?.length ? campaigns.data.map((campaign) => (
        <Card key={campaign.id} className="flex flex-wrap items-center justify-between gap-3 p-4">
          <div>
            <p className="font-medium">{campaign.name}</p>
            <p className="text-xs text-muted">{campaign.campaignType} · {campaign.status} · applied {campaign.timesApplied}</p>
          </div>
          {campaign.status !== "ACTIVE" ? <Button onClick={() => { void call(session, setSession, `/api/v1/campaigns/${campaign.id}`, { method: "PATCH", body: JSON.stringify({ status: "ACTIVE" }) }).then(() => campaigns.reload()) }}>Activate</Button> : <Button variant="secondary" onClick={() => { void call(session, setSession, `/api/v1/campaigns/${campaign.id}`, { method: "PATCH", body: JSON.stringify({ status: "PAUSED" }) }).then(() => campaigns.reload()) }}>Pause</Button>}
        </Card>
      )) : <Empty title="No campaigns" body="Welcome rewards, double stamps, and happy hour can be created when the plan and the implementation both allow them." />}
      <Card className="space-y-3 p-5">
        <Field label="Type">
          <select className={inputClass} value={type} onChange={(event) => setType(event.target.value)}>
            {campaignTypes.map(([value, , label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </Field>
        {decision && !decision.allowed ? <UpgradeNote reason={decision.reason} requiredPlan={decision.requiredPlan} message={decision.message} /> : (
          <form className="grid gap-3 md:grid-cols-2" onSubmit={create}>
            <Field label="Name"><input className={inputClass} name="name" required /></Field>
            {type === "HAPPY_HOUR" || type === "DOUBLE_STAMPS" ? <Field label="Multiplier"><input className={inputClass} name="multiplier" type="number" min={2} defaultValue={2} /></Field> : null}
            {type === "HAPPY_HOUR" ? <Field label="Start"><input className={inputClass} name="start" type="time" defaultValue="15:00" /></Field> : null}
            {type === "HAPPY_HOUR" ? <Field label="End"><input className={inputClass} name="end" type="time" defaultValue="17:00" /></Field> : null}
            <div className="md:col-span-2"><Button>Create draft</Button></div>
          </form>
        )}
        {error ? <ErrorNote message={error} /> : null}
        {notice ? <SuccessNote message={notice} /> : null}
      </Card>
    </div>
  )
}

export function AnalyticsPage() {
  const { session } = useAuth()
  const entitlements = useLoad<Entitlements>("/api/v1/billing/entitlements")
  const from = new Date()
  from.setDate(from.getDate() - 30)
  const overview = useLoad<Record<string, number | string | null>>(`/api/v1/analytics/overview?from=${from.toISOString()}`)
  const canExport = entitlements.data?.features.find((item) => item.feature === "analytics.export")
  if (!session) return null
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-3xl">Analytics</h1>
        {canExport?.allowed ? <Button onClick={() => {
          const base = (import.meta.env.VITE_API_URL || "http://localhost:8080").replace(/\/$/, "")
          void fetch(`${base}/api/v1/analytics/export?from=${encodeURIComponent(from.toISOString())}`, {
            headers: { Authorization: `Bearer ${session.accessToken}`, "X-Business-Id": session.businessId ?? "" },
          }).then(async (response) => {
            if (!response.ok) throw new Error("Export is not available")
            const blob = await response.blob()
            const url = URL.createObjectURL(blob)
            const link = document.createElement("a")
            link.href = url
            link.download = "taza-analytics.csv"
            link.click()
            URL.revokeObjectURL(url)
          })
        }}>Export CSV</Button> : canExport ? <UpgradeNote reason={canExport.reason} requiredPlan={canExport.requiredPlan} message={canExport.message} /> : null}
      </div>
      <p className="text-sm text-muted">Last 30 days. Recorded revenue is the sum of purchase amounts. It is not incremental revenue.</p>
      {overview.loading ? <Skeleton /> : overview.error ? <ErrorNote message={overview.error} onRetry={overview.reload} /> : (
        <Card className="grid gap-3 p-5 sm:grid-cols-3 text-sm">
          <p>Visits {overview.data?.visits ?? "—"}</p>
          <p>Stamps {overview.data?.stampsIssued ?? "—"}</p>
          <p>Returning {typeof overview.data?.returningCustomerRate === "number" ? percent(overview.data.returningCustomerRate) : "—"}</p>
          <p>Recorded revenue {typeof overview.data?.recordedRevenueMinor === "number" ? money(overview.data.recordedRevenueMinor) : "—"}</p>
        </Card>
      )}
    </div>
  )
}

export function EmployeesPage() {
  const { session, setSession } = useAuth()
  const people = useLoad<{ membershipId: string; fullName: string; email: string; role: string; status: string }[]>("/api/v1/employees")
  const usage = useLoad<Usage>("/api/v1/billing/usage")
  const [error, setError] = useState<string | null>(null)
  if (!session) return null
  async function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await call(session, setSession, "/api/v1/employees", {
        method: "POST",
        body: JSON.stringify({ fullName: form.get("fullName"), email: form.get("email"), password: form.get("password"), role: form.get("role") }),
      })
      setError(null)
      await people.reload()
      await usage.reload()
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not add the employee")
    }
  }
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Employees</h1>
      <p className="text-sm text-muted">Employee seats exclude the owner. Used {usage.data?.employees.used ?? "—"} of {usage.data?.employees.limit ?? "—"}.</p>
      {people.loading ? <Skeleton /> : people.data?.map((person) => (
        <Card key={person.membershipId} className="flex items-center justify-between p-4">
          <div><p>{person.fullName}</p><p className="text-xs text-muted">{person.email} · {person.role} · {person.status}</p></div>
          {person.role !== "BUSINESS_OWNER" && person.status === "ACTIVE" ? <Button variant="secondary" onClick={() => { void call(session, setSession, `/api/v1/employees/${person.membershipId}/disable`, { method: "POST" }).then(() => people.reload()) }}>Disable</Button> : null}
        </Card>
      ))}
      <Card className="p-5">
        <form className="grid gap-3 md:grid-cols-2" onSubmit={add}>
          {error ? <div className="md:col-span-2"><ErrorNote message={error} /></div> : null}
          <Field label="Name"><input className={inputClass} name="fullName" required /></Field>
          <Field label="Email"><input className={inputClass} name="email" type="email" required /></Field>
          <Field label="Temporary password" hint="At least 10 characters, with a letter and a number."><input className={inputClass} name="password" required /></Field>
          <Field label="Role"><select className={inputClass} name="role" defaultValue="EMPLOYEE"><option value="EMPLOYEE">Employee</option><option value="BUSINESS_MANAGER">Manager</option></select></Field>
          <div className="md:col-span-2"><Button>Add employee</Button></div>
        </form>
      </Card>
    </div>
  )
}

export function LocationsPage() {
  const { session, setSession } = useAuth()
  const locations = useLoad<{ id: string; name: string; city: string | null; status: string }[]>("/api/v1/locations")
  const usage = useLoad<Usage>("/api/v1/billing/usage")
  const [error, setError] = useState<string | null>(null)
  if (!session) return null
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Locations</h1>
      <p className="text-sm text-muted">Used {usage.data?.locations.used ?? "—"} of {usage.data?.locations.limit ?? "—"}. Disabling a location keeps its history.</p>
      {locations.data?.map((location) => (
        <Card key={location.id} className="flex items-center justify-between p-4">
          <div><p>{location.name}</p><p className="text-xs text-muted">{location.city || "No city"} · {location.status}</p></div>
          {location.status === "ACTIVE" ? <Button variant="secondary" onClick={() => { void call(session, setSession, `/api/v1/locations/${location.id}/disable`, { method: "POST" }).then(() => locations.reload()).catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Could not disable")) }}>Disable</Button> : null}
        </Card>
      ))}
      <form className="grid gap-3 md:grid-cols-3" onSubmit={(event) => {
        event.preventDefault()
        const form = new FormData(event.currentTarget)
        void call(session, setSession, "/api/v1/locations", { method: "POST", body: JSON.stringify({ name: form.get("name"), city: form.get("city"), address: form.get("address") }) })
          .then(() => locations.reload())
          .catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Could not add the location"))
      }}>
        {error ? <div className="md:col-span-3"><ErrorNote message={error} /></div> : null}
        <Field label="Name"><input className={inputClass} name="name" required /></Field>
        <Field label="City"><input className={inputClass} name="city" /></Field>
        <Field label="Address"><input className={inputClass} name="address" /></Field>
        <div className="md:col-span-3"><Button>Add location</Button></div>
      </form>
    </div>
  )
}
