import { useMemo, useState } from "react"
import { Link, NavLink, Route, Routes } from "react-router-dom"
import { Badge, Button, Card, ThemeToggle, Wordmark } from "@taza/ui/components"
import { money } from "@taza/ui/format"

const businessUrl = import.meta.env.VITE_BUSINESS_DASHBOARD_URL || "http://localhost:5173"
const adminUrl = import.meta.env.VITE_ADMIN_DASHBOARD_URL || "http://localhost:5174"

const nav = [
  ["/features", "Features"],
  ["/how-it-works", "How it works"],
  ["/pricing", "Pricing"],
  ["/industries", "Industries"],
  ["/faq", "FAQ"],
  ["/contact", "Contact"],
] as const

export function App() {
  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-10 border-b border-line bg-paper/90 backdrop-blur dark:border-white/10 dark:bg-pine-dark/90">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-3">
          <Link to="/"><Wordmark /></Link>
          <nav className="hidden items-center gap-4 text-sm text-muted md:flex">
            {nav.map(([to, label]) => <NavLink key={to} to={to} className={({ isActive }) => isActive ? "text-ink dark:text-paper" : ""}>{label}</NavLink>)}
          </nav>
          <div className="flex items-center gap-2">
            <ThemeToggle />
            <a className="hidden text-sm text-muted sm:inline" href={`${businessUrl}/login`}>Sign in</a>
            <a href={`${businessUrl}/register`}><Button>Start trial</Button></a>
          </div>
        </div>
        <nav className="flex gap-4 overflow-x-auto px-4 pb-3 text-sm text-muted md:hidden">
          {nav.map(([to, label]) => <NavLink key={to} to={to}>{label}</NavLink>)}
        </nav>
      </header>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/features" element={<Features />} />
        <Route path="/how-it-works" element={<How />} />
        <Route path="/pricing" element={<Pricing />} />
        <Route path="/industries" element={<Industries />} />
        <Route path="/faq" element={<Faq />} />
        <Route path="/contact" element={<Contact />} />
        <Route path="/privacy" element={<Legal title="Privacy Policy" body="This is a placeholder. It is not a privacy policy and it has not been reviewed by counsel. Replace it before collecting customer data in production." />} />
        <Route path="/terms" element={<Legal title="Terms and Conditions" body="This is a placeholder. It is not a contract and it has not been reviewed by counsel. Replace it before selling subscriptions." />} />
      </Routes>
      <footer className="border-t border-line px-4 py-8 text-sm text-muted dark:border-white/10">
        <div className="mx-auto flex max-w-6xl flex-wrap justify-between gap-3">
          <p>TAZA · The future of loyalty</p>
          <div className="flex gap-4">
            <Link to="/privacy">Privacy</Link>
            <Link to="/terms">Terms</Link>
            <a href={adminUrl}>Platform admin</a>
          </div>
        </div>
      </footer>
    </div>
  )
}

function Home() {
  return (
    <main>
      <section className="mx-auto grid max-w-6xl gap-10 px-4 py-16 lg:grid-cols-[1.1fr_0.9fr] lg:items-center">
        <div>
          <p className="text-xs uppercase tracking-[0.2em] text-sage">Digital loyalty for local businesses</p>
          <h1 className="mt-3 max-w-xl text-5xl leading-tight text-ink dark:text-paper">The future of loyalty.</h1>
          <p className="mt-4 max-w-xl text-lg text-muted">TAZA lets a business put a stamp card in Apple Wallet and Google Wallet. Customers do not install an app. Staff scan a code and record the visit.</p>
          <div className="mt-6 flex flex-wrap gap-3">
            <a href={`${businessUrl}/register`}><Button>Start a 14-day trial</Button></a>
            <Link to="/pricing"><Button variant="secondary">View pricing</Button></Link>
          </div>
        </div>
        <DemoCard />
      </section>
      <section className="mx-auto grid max-w-6xl gap-4 px-4 pb-16 md:grid-cols-3">
        {[["1", "Customer joins", "They open a link or scan a printed QR code and add the card to their wallet."], ["2", "Staff scan", "The TAZA Business app checks the employee, the business, and the subscription."], ["3", "Reward unlocks", "Stamps are stored as a ledger. The wallet update is queued afterwards."]].map(([step, title, body]) => (
          <Card key={step} className="p-5">
            <p className="text-xs text-sage">0{step}</p>
            <h2 className="mt-2 text-xl">{title}</h2>
            <p className="mt-2 text-sm text-muted">{body}</p>
          </Card>
        ))}
      </section>
    </main>
  )
}

function DemoCard() {
  const [stamps, setStamps] = useState(3)
  const required = 10
  return (
    <Card className="p-5">
      <div className="flex items-center justify-between">
        <p className="text-xs uppercase tracking-wide text-muted">Public demonstration</p>
        <Badge>Not a live merchant</Badge>
      </div>
      <div className="mt-4 rounded-2xl bg-pine p-5 text-white">
        <p className="text-xs tracking-[0.16em]">TAZA</p>
        <p className="mt-6 font-display text-2xl">Lunch Club</p>
        <p className="text-sm text-mist">Free lunch menu, including a drink and dessert</p>
        <div className="mt-4 flex flex-wrap gap-1.5">
          {Array.from({ length: required }).map((_, index) => <span key={index} className={`h-5 w-5 rounded-full border border-white/50 ${index < stamps ? "bg-white" : ""}`} />)}
        </div>
        <p className="mt-4 text-sm">{stamps} of {required}</p>
      </div>
      <div className="mt-4 flex gap-2">
        <Button onClick={() => setStamps((value) => Math.min(required, value + 1))}>Add a sample stamp</Button>
        <Button variant="secondary" onClick={() => setStamps(0)}>Reset</Button>
      </div>
      <p className="mt-3 text-xs text-muted">This card is drawn in the browser. It is not an Apple or Google Wallet pass and it is not connected to a business.</p>
    </Card>
  )
}

function Features() {
  const rows = [
    ["Stamp cards", "Available", "Configurable threshold, minimum purchase, daily cap, and reward reset."],
    ["Apple Wallet and Google Wallet", "Available when credentials are configured", "Without certificates or an issuer account, local development uses a labeled mock and does not produce a signed pass."],
    ["Enrollment page", "Available", "Public link and QR code. No customer app."],
    ["Staff scanner", "Available in the mobile app", "Requires a signed-in employee. The QR code alone cannot create a stamp."],
    ["Custom card branding", "Pro", "Logo, colors, and stamp icons where the wallet provider supports them."],
    ["Welcome, double stamps, happy hour", "Pro", "Implemented campaign types. They do not send promotional messages by themselves."],
    ["Points and spending rewards", "Coming soon", "Listed on higher plans commercially, and blocked until the engine exists."],
    ["Birthday, referral, recovery, VIP", "Coming soon", "The campaign model is ready. These types are not offered as working features."],
    ["Scheduled reports and automated campaigns", "Coming soon", "Not included in this release."],
  ]
  return (
    <Page title="Features" lede="A feature is shown as available only when the current release can actually do it.">
      <div className="space-y-3">
        {rows.map(([name, state, body]) => (
          <Card key={name} className="p-5">
            <div className="flex flex-wrap items-center gap-2"><h2 className="text-lg">{name}</h2><Badge tone={state === "Coming soon" ? "locked" : "good"}>{state}</Badge></div>
            <p className="mt-2 text-sm text-muted">{body}</p>
          </Card>
        ))}
      </div>
    </Page>
  )
}

function How() {
  return (
    <Page title="How it works" lede="The customer keeps the card they already have. The business keeps the rules.">
      <ol className="space-y-4 text-sm text-muted">
        <li>1. The owner creates a stamp program: reward, stamps required, minimum purchase, and how many stamps one person can earn on a local calendar day.</li>
        <li>2. The enrollment page explains the reward and the rules. Marketing email is a separate choice.</li>
        <li>3. An employee signs in to TAZA Business, scans the card, enters the amount, and confirms. The server decides if the visit qualifies.</li>
        <li>4. The stamp is stored. A wallet update is queued and retried. If the wallet provider is down, the stamp remains.</li>
        <li>5. A reward can be redeemed once. A second attempt is rejected.</li>
      </ol>
    </Page>
  )
}

const plans = [
  ["Essential", 1499, "One location, one program, two employee seats, wallet cards, and basic analytics."],
  ["Pro", 2999, "Three programs, five employees, branding, welcome and timed stamp campaigns, and exports."],
  ["Business", 5999, "Up to five locations, twenty employees, cross-location programs, and reduced TAZA branding on the enrollment page."],
] as const

function Pricing() {
  const [annual, setAnnual] = useState(false)
  return (
    <Page title="Pricing" lede="Prices are in EUR. Annual billing is ten times the monthly price, which is two months free. Taxes may be added by Stripe.">
      <Button variant="secondary" onClick={() => setAnnual((value) => !value)}>{annual ? "Show monthly prices" : "Show annual prices"}</Button>
      <div className="mt-6 grid gap-4 lg:grid-cols-3">
        {plans.map(([name, monthly, body]) => (
          <Card key={name} className="flex flex-col p-5">
            <h2 className="text-xl">{name}</h2>
            <p className="mt-3 font-display text-4xl">{money(annual ? monthly * 10 : monthly)}</p>
            <p className="text-xs text-muted">{annual ? "per year" : "per month"}</p>
            <p className="mt-3 flex-1 text-sm text-muted">{body}</p>
            <a className="mt-4" href={`${businessUrl}/register`}><Button className="w-full">Start trial</Button></a>
          </Card>
        ))}
      </div>
      <div className="mt-8"><Roi /></div>
    </Page>
  )
}

function Roi() {
  const [purchase, setPurchase] = useState(12)
  const [margin, setMargin] = useState(60)
  const [extra, setExtra] = useState(1)
  const [customers, setCustomers] = useState(200)
  const contribution = useMemo(() => customers * extra * purchase * (margin / 100), [customers, extra, purchase, margin])
  return (
    <Card className="p-5">
      <h2 className="text-xl">Subscription ROI calculator</h2>
      <p className="mt-2 text-sm text-muted">This uses only the numbers you type. It is not a TAZA measurement and it is not a promise of extra visits.</p>
      <div className="mt-4 grid gap-3 md:grid-cols-2">
        <label className="text-sm">Average purchase (EUR)<input className="mt-1 w-full rounded-lg border border-line px-3 py-2 dark:border-white/10 dark:bg-pine-dark" type="number" min={0} value={purchase} onChange={(event) => setPurchase(Number(event.target.value))} /></label>
        <label className="text-sm">Contribution margin (%)<input className="mt-1 w-full rounded-lg border border-line px-3 py-2 dark:border-white/10 dark:bg-pine-dark" type="number" min={0} max={100} value={margin} onChange={(event) => setMargin(Number(event.target.value))} /></label>
        <label className="text-sm">Estimated extra visits per customer each month<input className="mt-1 w-full rounded-lg border border-line px-3 py-2 dark:border-white/10 dark:bg-pine-dark" type="number" min={0} step="0.1" value={extra} onChange={(event) => setExtra(Number(event.target.value))} /></label>
        <label className="text-sm">Customers<input className="mt-1 w-full rounded-lg border border-line px-3 py-2 dark:border-white/10 dark:bg-pine-dark" type="number" min={0} value={customers} onChange={(event) => setCustomers(Number(event.target.value))} /></label>
      </div>
      <p className="mt-4 text-sm">Estimated extra contribution per month: <span className="font-display text-2xl">{new Intl.NumberFormat("de-DE", { style: "currency", currency: "EUR" }).format(contribution)}</span></p>
      <p className="mt-2 text-xs text-muted">customers × extra visits × average purchase × margin. Compare that figure with the plan price yourself.</p>
    </Card>
  )
}

function Industries() {
  const items = ["Cafés", "Bakeries", "Restaurants", "Salons", "Studios", "Independent retail"]
  return (
    <Page title="Industries" lede="TAZA is aimed at businesses that already know their regulars and want a card in the wallet they use. These are examples, not a customer list.">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {items.map((item) => <Card key={item} className="p-5"><h2 className="text-lg">{item}</h2><p className="mt-2 text-sm text-muted">One reward, a clear threshold, and a scan at the counter.</p></Card>)}
      </div>
    </Page>
  )
}

function Faq() {
  const items = [
    ["Do customers install an app?", "No. They use a link or QR code and can add the card to Apple Wallet or Google Wallet when those providers are configured."],
    ["Can staff stamp a card offline?", "No. A stamp is recorded only after the server accepts it."],
    ["What happens if the subscription is unpaid?", "Loyalty operations stop. Customer history, stamps, and rewards stay. The owner can still open billing, settings, support, and export."],
    ["Does a downgrade delete programs?", "No. The owner disables anything above the new limit. Data is kept."],
    ["Is the trial a charge?", "The first checkout can include a 14-day trial. Access after that depends on a confirmed Stripe subscription, not on the success-page redirect."],
  ]
  return (
    <Page title="FAQ" lede="Short answers. The product documentation has the operational detail.">
      <div className="space-y-3">
        {items.map(([q, a]) => <Card key={q} className="p-5"><h2 className="text-lg">{q}</h2><p className="mt-2 text-sm text-muted">{a}</p></Card>)}
      </div>
    </Page>
  )
}

function Contact() {
  return (
    <Page title="Contact" lede="There is no public contact inbox connected to this website yet.">
      <Card className="p-5 text-sm">
        <p>Email <a className="underline" href="mailto:hello@taza.dev">hello@taza.dev</a> once that address is yours.</p>
        <p className="mt-3 text-muted">Business owners who already have an account can open a support case from the dashboard. That case is stored for the signed-in business.</p>
      </Card>
    </Page>
  )
}

function Legal({ title, body }: { title: string; body: string }) {
  return <Page title={title} lede={body}><Badge tone="warn">Draft placeholder</Badge></Page>
}

function Page({ title, lede, children }: { title: string; lede: string; children: React.ReactNode }) {
  return (
    <main className="mx-auto max-w-6xl px-4 py-12">
      <h1 className="text-4xl">{title}</h1>
      <p className="mt-3 max-w-2xl text-muted">{lede}</p>
      <div className="mt-8">{children}</div>
    </main>
  )
}
