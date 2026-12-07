import { useEffect, useState, type FormEvent } from "react"
import { Link, Route, Routes, useParams } from "react-router-dom"
import { api } from "@taza/ui/api"
import { Badge, Button, Card, Empty, ErrorNote, Field, Skeleton, SuccessNote, ThemeToggle, Wordmark, inputClass } from "@taza/ui/components"
import { money, when } from "@taza/ui/format"

const KEY = "taza-customer-token"
const base = () => (import.meta.env.VITE_API_URL || "http://localhost:8080").replace(/\/$/, "")

type Program = {
  slug: string
  businessName: string
  programName: string
  rewardName: string
  rewardDescription: string | null
  description: string | null
  terms: string | null
  stampsRequired: number
  minPurchaseAmountMinor: number
  currency: string
  maxStampsPerDay: number | null
  backgroundColor: string
  foregroundColor: string
  showTazaBranding: boolean
  acceptingEnrollments: boolean
}

type EnrollResult = {
  portalToken: string
  publicCode: string
  newCard: boolean
  program: Program
  wallet: { apple: { mode: string; detail: string }; google: { mode: string; detail: string } }
}

export function App() {
  return (
    <div className="min-h-screen">
      <header className="mx-auto flex max-w-lg items-center justify-between px-4 py-4">
        <Wordmark />
        <ThemeToggle />
      </header>
      <main className="mx-auto max-w-lg space-y-4 px-4 pb-16">
        <Routes>
          <Route path="/" element={<Empty title="Your card lives with the business" body="Open the enrollment link from the business, or the QR code at the counter." />} />
          <Route path="/enroll/:slug" element={<Enroll />} />
          <Route path="/card" element={<CardPage />} />
          <Route path="/privacy" element={<Card className="p-5 text-sm text-muted"><h1 className="text-2xl text-ink dark:text-paper">Privacy</h1><p className="mt-3">This page is a placeholder. The business that invited you is the controller of the loyalty record. TAZA stores the details you submit, your stamp ledger, and your marketing choice separately from enrollment. This text has not been legally reviewed.</p></Card>} />
        </Routes>
      </main>
    </div>
  )
}

function Enroll() {
  const { slug = "" } = useParams()
  const [program, setProgram] = useState<Program | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [result, setResult] = useState<EnrollResult | null>(null)
  useEffect(() => {
    void api<Program>(`/api/v1/public/enroll/${slug}`).then(setProgram).catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "This program is not available"))
  }, [slug])
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    setError(null)
    try {
      const enrolled = await api<EnrollResult>(`/api/v1/public/enroll/${slug}`, {
        method: "POST",
        body: JSON.stringify({
          firstName: form.get("firstName"),
          email: form.get("email"),
          phone: form.get("phone"),
          marketingConsent: form.get("marketing") === "on",
        }),
      })
      localStorage.setItem(KEY, enrolled.portalToken)
      setResult(enrolled)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Enrollment failed")
    }
  }
  if (error && !program) return <ErrorNote message={error} />
  if (!program) return <Skeleton />
  if (result) return <Joined result={result} />
  return (
    <div className="space-y-4">
      {program.showTazaBranding ? <Badge>TAZA loyalty card</Badge> : null}
      <Card className="p-5" >
        <div className="rounded-2xl p-5" style={{ background: program.backgroundColor, color: program.foregroundColor }}>
          <p className="text-xs opacity-80">{program.businessName}</p>
          <h1 className="mt-4 text-3xl">{program.programName}</h1>
          <p className="mt-2">{program.rewardName}</p>
        </div>
        <p className="mt-4 text-sm text-muted">{program.rewardDescription}</p>
        <ul className="mt-3 space-y-1 text-sm text-muted">
          <li>{program.stampsRequired} qualifying visits unlock the reward.</li>
          <li>Minimum purchase {money(program.minPurchaseAmountMinor, program.currency)}.</li>
          <li>{program.maxStampsPerDay ? `At most ${program.maxStampsPerDay} stamp per local day.` : "Daily stamp limits are set by the business."}</li>
        </ul>
        {program.terms ? <p className="mt-3 text-xs text-muted">{program.terms}</p> : null}
      </Card>
      {!program.acceptingEnrollments ? <ErrorNote message="This business is not accepting new cards right now. Existing cards stay in the wallet, but new enrollment is paused." /> : (
        <form className="space-y-3" onSubmit={submit}>
          {error ? <ErrorNote message={error} /> : null}
          <Field label="First name" hint="Optional. A name makes it easier for staff to greet you."><input className={inputClass} name="firstName" /></Field>
          <Field label="Email" hint="Optional. Used if you want a copy of your card or to recover this page."><input className={inputClass} name="email" type="email" /></Field>
          <Field label="Phone" hint="Optional."><input className={inputClass} name="phone" /></Field>
          <label className="flex items-start gap-2 text-sm text-muted"><input name="marketing" type="checkbox" /> Send me occasional offers. This is separate from joining the loyalty program. You can change it later.</label>
          <p className="text-xs text-muted">Joining stores the details you choose to enter, your card progress, and the consent choice. The privacy notice for this business should be linked here before production use. <Link className="underline" to="/privacy">Placeholder</Link></p>
          <Button className="w-full">Join</Button>
        </form>
      )}
    </div>
  )
}

function Joined({ result }: { result: EnrollResult }) {
  return (
    <div className="space-y-4">
      <SuccessNote message={result.newCard ? "You are enrolled." : "You already had a card. Here it is again."} />
      <Card className="p-5">
        <p className="text-xs text-muted">Show this code to staff</p>
        <p className="mt-2 font-mono text-lg">{result.publicCode}</p>
      </Card>
      <WalletActions token={result.portalToken} wallet={result.wallet} />
      <Link to="/card"><Button variant="secondary" className="w-full">View progress</Button></Link>
    </div>
  )
}

function WalletActions({ token, wallet }: { token: string; wallet?: EnrollResult["wallet"] }) {
  const [google, setGoogle] = useState<string | null>(null)
  const [note, setNote] = useState<string | null>(wallet ? `${wallet.apple.detail} ${wallet.google.detail}` : null)
  async function apple() {
    const response = await fetch(`${base()}/api/v1/portal/wallet/apple`, { headers: { Authorization: `Bearer ${token}` } })
    if (!response.ok) {
      const body = await response.json().catch(() => null) as { error?: { message?: string } } | null
      setNote(body?.error?.message || "Apple Wallet is not configured on this server, so no pass file was created.")
      return
    }
    const blob = await response.blob()
    const url = URL.createObjectURL(blob)
    const link = document.createElement("a")
    link.href = url
    link.download = "taza.pkpass"
    link.click()
    URL.revokeObjectURL(url)
  }
  async function loadGoogle() {
    const response = await fetch(`${base()}/api/v1/portal/wallet/google`, { headers: { Authorization: `Bearer ${token}` } })
    const body = await response.json() as { url?: string; error?: { message?: string } }
    if (!response.ok || !body.url) {
      setNote(body.error?.message || "Google Wallet is not configured on this server.")
      return
    }
    setGoogle(body.url)
  }
  return (
    <Card className="space-y-3 p-5">
      <h2 className="text-lg">Add the card</h2>
      <p className="text-sm text-muted">No app install. A pass is created only when the server has real Apple or Google credentials.</p>
      <Button className="w-full" onClick={() => void apple()}>Add to Apple Wallet</Button>
      {google ? <a href={google}><Button className="w-full" variant="secondary">Add to Google Wallet</Button></a> : <Button className="w-full" variant="secondary" onClick={() => void loadGoogle()}>Prepare Google Wallet</Button>}
      {note ? <p className="text-xs text-muted">{note}</p> : null}
    </Card>
  )
}

function CardPage() {
  const token = localStorage.getItem(KEY)
  const [card, setCard] = useState<{ customer: { firstName: string; publicCode: string }; card: { stampBalance: number; lifetimeStamps: number }; rewards: { id: string; name: string; expiresAt: string }[] } | null>(null)
  const [rows, setRows] = useState<{ type: string; stampsDelta: number; createdAt: string; note: string | null }[]>([])
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  useEffect(() => {
    if (!token) return
    void fetch(`${base()}/api/v1/portal/card`, { headers: { Authorization: `Bearer ${token}` } }).then(async (response) => {
      if (!response.ok) throw new Error("Sign in again from the enrollment page.")
      setCard(await response.json())
    }).catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Could not load the card"))
    void fetch(`${base()}/api/v1/portal/transactions`, { headers: { Authorization: `Bearer ${token}` } }).then(async (response) => { if (response.ok) setRows(await response.json()) })
  }, [token])
  if (!token) return <Empty title="No card on this device" body="Join from the business enrollment link. This browser will remember the card afterwards." />
  if (error) return <ErrorNote message={error} />
  if (!card) return <Skeleton />
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">{card.customer.firstName || "Your card"}</h1>
      <Card className="p-5">
        <p className="font-mono">{card.customer.publicCode}</p>
        <p className="mt-3 font-display text-4xl">{card.card.stampBalance}</p>
        <p className="text-sm text-muted">current stamps · {card.card.lifetimeStamps} lifetime</p>
      </Card>
      <WalletActions token={token} />
      <Card className="p-5">
        <h2 className="text-lg">Rewards</h2>
        {card.rewards.length ? card.rewards.map((reward) => <p key={reward.id} className="mt-2 text-sm">{reward.name} · expires {when(reward.expiresAt)}</p>) : <p className="mt-2 text-sm text-muted">No reward is ready to redeem.</p>}
      </Card>
      <Card className="p-5">
        <h2 className="text-lg">History</h2>
        {rows.length ? rows.map((row, index) => <p key={index} className="mt-2 text-sm">{when(row.createdAt)} · {row.type} · {row.stampsDelta}</p>) : <p className="mt-2 text-sm text-muted">No visits yet.</p>}
      </Card>
      <Card className="space-y-3 p-5">
        <h2 className="text-lg">Account</h2>
        {notice ? <SuccessNote message={notice} /> : null}
        <Button variant="secondary" onClick={() => {
          void fetch(`${base()}/api/v1/portal/consent`, { method: "POST", headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" }, body: JSON.stringify({ granted: true }) }).then(() => setNotice("Marketing email consent saved."))
        }}>Allow marketing email</Button>
        <Button variant="ghost" onClick={() => {
          void fetch(`${base()}/api/v1/portal/consent`, { method: "POST", headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" }, body: JSON.stringify({ granted: false }) }).then(() => setNotice("Marketing email consent withdrawn."))
        }}>Withdraw marketing email</Button>
        <Button variant="secondary" onClick={() => {
          void fetch(`${base()}/api/v1/portal/export`, { headers: { Authorization: `Bearer ${token}` } }).then(async (response) => {
            const blob = await response.blob()
            const url = URL.createObjectURL(blob)
            const link = document.createElement("a")
            link.href = url
            link.download = "taza-export.json"
            link.click()
          })
        }}>Download my data</Button>
        <Button variant="danger" onClick={() => {
          void fetch(`${base()}/api/v1/portal/account`, { method: "DELETE", headers: { Authorization: `Bearer ${token}` } }).then(() => {
            localStorage.removeItem(KEY)
            setNotice("This card was anonymized. Staff can no longer look it up by the old code.")
          })
        }}>Delete my details</Button>
      </Card>
    </div>
  )
}
