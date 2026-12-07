import { useEffect, useState, type FormEvent } from "react"
import { Link, useParams } from "react-router-dom"
import QRCode from "qrcode"
import { Badge, Button, Card, Empty, ErrorNote, Field, Skeleton, SuccessNote, UpgradeNote, inputClass } from "@taza/ui/components"
import { money, when } from "@taza/ui/format"
import { call, useLoad } from "./data"
import { useAuth } from "./session"
import type { Customer, Entitlements, FeatureDecision, Program } from "./types"

const portal = import.meta.env.VITE_CUSTOMER_PORTAL_URL || "http://localhost:5176"

function feature(data: Entitlements | null, key: string) {
  return data?.features.find((item) => item.feature === key)
}

export function ProgramsPage() {
  const { session, setSession } = useAuth()
  const programs = useLoad<Program[]>("/api/v1/programs")
  const entitlements = useLoad<Entitlements>("/api/v1/billing/entitlements")
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  if (!session) return null
  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setError(null)
    try {
      await call(session, setSession, "/api/v1/programs", {
        method: "POST",
        body: JSON.stringify({
          name: form.get("name"),
          rewardName: form.get("rewardName"),
          stampsRequired: Number(form.get("stampsRequired")),
          minPurchaseAmountMinor: Math.round(Number(form.get("minimum")) * 100),
          maxStampsPerDay: Number(form.get("maxPerDay")),
          resetBehavior: form.get("resetBehavior"),
        }),
      })
      setNotice("Program created.")
      event.currentTarget.reset()
      await programs.reload()
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not create the program")
    }
  }
  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-3xl">Loyalty programs</h1>
        <p className="mt-1 text-sm text-muted">Stamp rules are configuration. The Crocante lunch program is seeded data, not a special case in the engine.</p>
      </header>
      {programs.loading ? <Skeleton /> : programs.error ? <ErrorNote message={programs.error} onRetry={programs.reload} /> : programs.data?.length ? (
        <div className="space-y-3">
          {programs.data.map((program) => <ProgramCard key={program.id} program={program} />)}
        </div>
      ) : <Empty title="No programs yet" body="Create a stamp program with a reward, a threshold, and a minimum purchase." />}
      <Card className="p-5">
        <h2 className="text-lg">New program</h2>
        <p className="mt-1 text-sm text-muted">{entitlements.data ? `${entitlements.data.subscription.planName} allows ${entitlements.data.limits["loyalty.programs"] ?? "—"} active programs.` : ""}</p>
        <form className="mt-4 grid gap-3 md:grid-cols-2" onSubmit={create}>
          {error ? <div className="md:col-span-2"><ErrorNote message={error} /></div> : null}
          {notice ? <div className="md:col-span-2"><SuccessNote message={notice} /></div> : null}
          <Field label="Program name"><input className={inputClass} name="name" required /></Field>
          <Field label="Reward name"><input className={inputClass} name="rewardName" required /></Field>
          <Field label="Stamps required"><input className={inputClass} name="stampsRequired" type="number" min={1} defaultValue={10} required /></Field>
          <Field label="Minimum purchase (EUR)"><input className={inputClass} name="minimum" type="number" min={0} step="0.01" defaultValue={5} required /></Field>
          <Field label="Maximum stamps per day"><input className={inputClass} name="maxPerDay" type="number" min={1} defaultValue={1} required /></Field>
          <Field label="After a reward">
            <select className={inputClass} name="resetBehavior" defaultValue="ROLLOVER">
              <option value="ROLLOVER">Keep extra stamps</option>
              <option value="RESET">Start again at zero</option>
            </select>
          </Field>
          <div className="md:col-span-2"><Button>Create program</Button></div>
        </form>
      </Card>
    </div>
  )
}

function ProgramCard({ program }: { program: Program }) {
  const [src, setSrc] = useState("")
  const url = `${portal}/enroll/${program.publicSlug}`
  useEffect(() => {
    void QRCode.toDataURL(url, { margin: 1, width: 280 }).then(setSrc)
  }, [url])
  return (
    <Card className="grid gap-4 p-5 md:grid-cols-[1fr_180px]">
      <div>
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="text-xl">{program.name}</h2>
          <Badge tone={program.status === "ACTIVE" ? "good" : "neutral"}>{program.status}</Badge>
        </div>
        <p className="mt-2 text-sm text-muted">{program.stampsRequired} stamps · minimum {money(program.minPurchaseAmountMinor, program.currency)} · {program.maxStampsPerDay ?? "no"} stamp limit per local day · {program.rewardName}</p>
        <p className="mt-3 text-sm">Enrollment link</p>
        <a className="break-all text-sm text-pine underline dark:text-paper" href={url}>{url}</a>
      </div>
      <div className="text-center">
        {src ? <img alt={`Enrollment QR for ${program.name}`} className="mx-auto h-36 w-36" src={src} /> : <Skeleton className="mx-auto h-36 w-36" />}
        <button className="no-print mt-2 text-xs underline" type="button" onClick={() => window.print()}>Print QR</button>
      </div>
    </Card>
  )
}

type Design = {
  template: string
  backgroundColor: string
  foregroundColor: string
  labelColor: string
  stampIcon: string
  logoAssetId: string | null
  stripAssetId: string | null
  showTazaBranding: boolean
}

export function DesignerPage() {
  const { session, setSession } = useAuth()
  const programs = useLoad<Program[]>("/api/v1/programs")
  const entitlements = useLoad<Entitlements>("/api/v1/billing/entitlements")
  const [id, setId] = useState("")
  const [design, setDesign] = useState<Design | null>(null)
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const program = programs.data?.find((item) => item.id === id) ?? programs.data?.[0]
  useEffect(() => {
    if (!program) return
    setId(program.id)
    try {
      setDesign(JSON.parse(program.designJson) as Design)
    } catch {
      setDesign(null)
    }
  }, [program])
  if (!session) return null
  const colors = feature(entitlements.data, "branding.custom_colors")
  const logo = feature(entitlements.data, "branding.custom_logo")
  const icons = feature(entitlements.data, "branding.custom_stamp_icons")
  const white = feature(entitlements.data, "branding.white_label")
  async function save(event: FormEvent) {
    event.preventDefault()
    if (!program || !design) return
    setError(null)
    try {
      await call(session, setSession, `/api/v1/programs/${program.id}`, {
        method: "PATCH",
        body: JSON.stringify({
          name: program.name,
          rewardName: program.rewardName,
          stampsRequired: program.stampsRequired,
          minPurchaseAmountMinor: program.minPurchaseAmountMinor,
          design,
        }),
      })
      setMessage("Design saved. Wallet passes update the next time a pass is synchronized.")
      await programs.reload()
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not save the design")
    }
  }
  async function upload(file: File) {
    if (!session) return
    const body = new FormData()
    body.set("file", file)
    const asset = await call<{ id: string }>(session, setSession, "/api/v1/assets", { method: "POST", body })
    setDesign((current) => current ? { ...current, logoAssetId: asset.id } : current)
  }
  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-3xl">Card designer</h1>
        <p className="mt-1 max-w-2xl text-sm text-muted">These previews are approximations. Apple Wallet and Google Wallet render the installed card with their own layouts and restrictions.</p>
      </header>
      {programs.loading ? <Skeleton /> : !program || !design ? <Empty title="No program to design" body="Create a loyalty program first." /> : (
        <form className="grid gap-6 lg:grid-cols-[320px_1fr]" onSubmit={save}>
          <Card className="space-y-4 p-5">
            <Field label="Program">
              <select className={inputClass} value={program.id} onChange={(event) => setId(event.target.value)}>
                {programs.data?.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
              </select>
            </Field>
            <Field label="Template">
              <select className={inputClass} value={design.template} onChange={(event) => setDesign({ ...design, template: event.target.value })}>
                <option value="standard">Standard</option>
                <option value="contrast">High contrast</option>
              </select>
            </Field>
            <Locked label="Colors" decision={colors}>
              <Field label="Background"><input className={inputClass} type="color" value={design.backgroundColor} onChange={(event) => setDesign({ ...design, backgroundColor: event.target.value })} /></Field>
              <Field label="Text"><input className={inputClass} type="color" value={design.foregroundColor} onChange={(event) => setDesign({ ...design, foregroundColor: event.target.value })} /></Field>
            </Locked>
            <Locked label="Stamp icon" decision={icons}>
              <select className={inputClass} value={design.stampIcon} onChange={(event) => setDesign({ ...design, stampIcon: event.target.value })}>
                <option value="circle">Circle</option>
                <option value="star">Star</option>
                <option value="cup">Cup</option>
              </select>
            </Locked>
            <Locked label="Logo" decision={logo}>
              <input accept="image/png,image/jpeg" type="file" onChange={(event) => { const file = event.target.files?.[0]; if (file) void upload(file).catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Upload failed")) }} />
              <p className="text-xs text-muted">PNG or JPEG, 64 to 4096 px, up to 2 MB.</p>
            </Locked>
            <Locked label="Reduced TAZA branding" decision={white}>
              <label className="flex items-center gap-2 text-sm"><input checked={!design.showTazaBranding} type="checkbox" onChange={(event) => setDesign({ ...design, showTazaBranding: !event.target.checked })} /> Hide TAZA on the enrollment page where the plan allows it. Wallet passes still follow Apple and Google rules.</label>
            </Locked>
            {error ? <ErrorNote message={error} /> : null}
            {message ? <SuccessNote message={message} /> : null}
            <Button>Save design</Button>
          </Card>
          <div className="grid gap-4 md:grid-cols-2">
            <Preview title="Approximate Apple Wallet preview" design={design} program={program} />
            <Preview title="Approximate Google Wallet preview" design={design} program={program} />
          </div>
        </form>
      )}
    </div>
  )
}

function Locked({ label, decision, children }: { label: string; decision?: FeatureDecision; children: React.ReactNode }) {
  if (decision && !decision.allowed) {
    return (
      <div className="space-y-2">
        <p className="text-sm font-medium">{label}</p>
        <UpgradeNote reason={decision.reason} requiredPlan={decision.requiredPlan} message={decision.message} />
      </div>
    )
  }
  return <div className="space-y-2">{children}</div>
}

function Preview({ title, design, program }: { title: string; design: Design; program: Program }) {
  const filled = Math.min(3, program.stampsRequired)
  return (
    <Card className="p-4">
      <p className="text-xs uppercase tracking-wide text-muted">{title}</p>
      <div className="mt-3 overflow-hidden rounded-2xl p-4" style={{ background: design.backgroundColor, color: design.foregroundColor }}>
        <p className="text-xs opacity-80">{design.showTazaBranding ? "TAZA" : "Merchant card"}</p>
        <p className="mt-4 font-display text-xl">{program.name}</p>
        <p className="text-sm opacity-90">{program.rewardName}</p>
        <div className="mt-4 flex flex-wrap gap-1.5">
          {Array.from({ length: program.stampsRequired }).map((_, index) => (
            <span key={index} className="grid h-6 w-6 place-items-center rounded-full border text-[10px]" style={{ borderColor: design.foregroundColor, opacity: index < filled ? 1 : 0.35 }}>
              {design.stampIcon === "star" ? "★" : design.stampIcon === "cup" ? "•" : index < filled ? "●" : ""}
            </span>
          ))}
        </div>
      </div>
      <p className="mt-3 text-xs text-muted">Not the native card. Provider rendering can differ.</p>
    </Card>
  )
}

export function CustomersPage() {
  const [query, setQuery] = useState("")
  const customers = useLoad<Customer[]>(`/api/v1/customers?query=${encodeURIComponent(query)}`)
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Customers</h1>
      <input className={inputClass} placeholder="Search name, email, or card code" value={query} onChange={(event) => setQuery(event.target.value)} />
      {customers.loading ? <Skeleton /> : customers.error ? <ErrorNote message={customers.error} onRetry={customers.reload} /> : customers.data?.length ? (
        <div className="overflow-x-auto rounded-2xl border border-line bg-white dark:border-white/10 dark:bg-[#16362f]">
          <table className="w-full text-left text-sm">
            <thead className="text-muted"><tr><th className="px-4 py-3">Name</th><th>Email</th><th>Code</th><th>Joined</th></tr></thead>
            <tbody>
              {customers.data.map((customer) => (
                <tr key={customer.id} className="border-t border-line dark:border-white/10">
                  <td className="px-4 py-3"><Link className="underline" to={`/customers/${customer.id}`}>{customer.firstName || "Customer"}</Link></td>
                  <td>{customer.email || "—"}</td>
                  <td className="font-mono text-xs">{customer.publicCode}</td>
                  <td>{when(customer.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : <Empty title="No customers" body="Customers appear after they enroll from the public QR or link." />}
    </div>
  )
}

export function CustomerPage() {
  const { id = "" } = useParams()
  const { session, setSession } = useAuth()
  const detail = useLoad<{ customer: Customer; cards: { stampBalance: number; programId: string }[]; rewards: { id: string; rewardName: string; status: string }[] }>(`/api/v1/customers/${id}`)
  const [amount, setAmount] = useState("6.50")
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  if (!session) return null
  async function purchase(event: FormEvent) {
    event.preventDefault()
    if (!detail.data) return
    setError(null)
    try {
      const outcome = await call<{ eligible: boolean; rejectionReason: string | null; stampsIssued: number; stampBalance: number | null }>(session, setSession, "/api/v1/loyalty/purchases", {
        method: "POST",
        body: JSON.stringify({
          code: detail.data.customer.publicCode,
          amountMinor: Math.round(Number(amount) * 100),
          idempotencyKey: crypto.randomUUID(),
        }),
      })
      setMessage(outcome.eligible ? `Stamp recorded. Balance ${outcome.stampBalance}.` : `Purchase saved without a stamp: ${outcome.rejectionReason}`)
      await detail.reload()
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Purchase failed")
    }
  }
  if (detail.loading) return <Skeleton />
  if (detail.error || !detail.data) return <ErrorNote message={detail.error || "Customer not found"} />
  const customer = detail.data.customer
  return (
    <div className="space-y-4">
      <Link className="text-sm underline" to="/customers">Customers</Link>
      <h1 className="text-3xl">{customer.firstName || "Customer"}</h1>
      <p className="font-mono text-sm">{customer.publicCode}</p>
      <p className="text-sm text-muted">Balance {detail.data.cards[0]?.stampBalance ?? 0}</p>
      <Card className="space-y-3 p-5">
        <h2 className="text-lg">Record a visit</h2>
        <p className="text-sm text-muted">Staff must be signed in. The card code alone never authorizes a stamp. Scanning lives in the mobile app; this form uses the same API.</p>
        <form className="flex flex-wrap items-end gap-3" onSubmit={purchase}>
          <Field label="Amount (EUR)"><input className={inputClass} value={amount} onChange={(event) => setAmount(event.target.value)} /></Field>
          <Button>Confirm purchase</Button>
        </form>
        {error ? <ErrorNote message={error} /> : null}
        {message ? <SuccessNote message={message} /> : null}
      </Card>
      <Button variant="danger" onClick={() => { void call(session, setSession, `/api/v1/customers/${id}/anonymize`, { method: "POST" }).then(() => detail.reload()) }}>Anonymize customer</Button>
    </div>
  )
}

export function RewardsPage() {
  const { session, setSession } = useAuth()
  const rewards = useLoad<{ id: string; customerId: string; name: string; status: string; earnedAt: string; expiresAt: string | null }[]>("/api/v1/rewards")
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  if (!session) return null
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Rewards</h1>
      {message ? <SuccessNote message={message} /> : null}
      {error ? <ErrorNote message={error} /> : null}
      {rewards.loading ? <Skeleton /> : rewards.error ? <ErrorNote message={rewards.error} onRetry={rewards.reload} /> : rewards.data?.length ? (
        <div className="space-y-2">
          {rewards.data.map((reward) => (
            <Card key={reward.id} className="flex flex-wrap items-center justify-between gap-3 p-4">
              <div>
                <p className="font-medium">{reward.name}</p>
                <p className="text-xs text-muted">{reward.status} · earned {when(reward.earnedAt)} · expires {when(reward.expiresAt)}</p>
              </div>
              {reward.status === "AVAILABLE" ? <Button onClick={() => {
                void call(session, setSession, "/api/v1/loyalty/redemptions", { method: "POST", body: JSON.stringify({ rewardId: reward.id, idempotencyKey: crypto.randomUUID() }) })
                  .then(() => { setMessage("Reward redeemed once."); setError(null); return rewards.reload() })
                  .catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Redemption failed"))
              }}>Redeem</Button> : <Badge>{reward.status}</Badge>}
            </Card>
          ))}
        </div>
      ) : <Empty title="No rewards yet" body="Rewards appear when a card reaches its stamp threshold." />}
    </div>
  )
}

export function TransactionsPage() {
  const rows = useLoad<{ id: string; type: string; stampsDelta: number; stampBalanceAfter: number; createdAt: string; note: string | null }[]>("/api/v1/loyalty/transactions")
  if (rows.loading) return <Skeleton />
  if (rows.error) return <ErrorNote message={rows.error} onRetry={rows.reload} />
  if (!rows.data?.length) return <Empty title="No transactions" body="Stamp and redemption entries will appear here." />
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Transactions</h1>
      <div className="overflow-x-auto rounded-2xl border border-line bg-white dark:border-white/10 dark:bg-[#16362f]">
        <table className="w-full text-left text-sm">
          <thead className="text-muted"><tr><th className="px-4 py-3">When</th><th>Type</th><th>Change</th><th>Balance</th><th>Note</th></tr></thead>
          <tbody>
            {rows.data.map((row) => (
              <tr key={row.id} className="border-t border-line dark:border-white/10">
                <td className="px-4 py-3">{when(row.createdAt)}</td>
                <td>{row.type}</td>
                <td>{row.stampsDelta}</td>
                <td>{row.stampBalanceAfter}</td>
                <td>{row.note || "—"}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}
