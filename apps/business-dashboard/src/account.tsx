import { useState } from "react"
import { useSearchParams } from "react-router-dom"
import { Badge, Button, Card, Empty, ErrorNote, Field, Skeleton, SuccessNote, inputClass } from "@taza/ui/components"
import { money, when } from "@taza/ui/format"
import { call, useLoad } from "./data"
import { useAuth } from "./session"
import type { Plan, SubscriptionView, Usage } from "./types"

export function SubscriptionPage() {
  const { session, setSession } = useAuth()
  const plans = useLoad<Plan[]>("/api/v1/billing/plans")
  const subscription = useLoad<SubscriptionView>("/api/v1/billing/subscription")
  const usage = useLoad<Usage>("/api/v1/billing/usage")
  const invoices = useLoad<{ id: string; status: string; amountDueMinor: number; currency: string; hostedInvoiceUrl: string | null; createdAt: string }[]>("/api/v1/billing/invoices")
  const [annual, setAnnual] = useState(false)
  const checkoutState = new URLSearchParams(window.location.search).get("checkout")
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const owner = session?.memberships.find((item) => item.businessId === session.businessId)?.role === "BUSINESS_OWNER"
  if (!session) return null
  if (!owner) return <ErrorNote message="Only the business owner can manage billing. Loyalty data remains available according to the subscription." />
  async function checkout(planCode: string) {
    setError(null)
    try {
      const result = await call<{ url: string; message: string | null; scheduled: boolean }>(session, setSession, "/api/v1/billing/checkout", {
        method: "POST",
        body: JSON.stringify({ planCode, interval: annual ? "YEARLY" : "MONTHLY" }),
      })
      if (result.scheduled) {
        setNotice(result.message || "The change is scheduled for the end of the current period. Nothing was deleted.")
        await subscription.reload()
        return
      }
      window.location.assign(result.url)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Checkout failed")
    }
  }
  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-3xl">Subscription</h1>
          <p className="mt-1 text-sm text-muted">Payment is confirmed by Stripe webhooks, not by returning to this page.</p>
          {checkoutState === "success" ? <p className="mt-2 text-sm">Stripe sent you back here. The plan changes only after the webhook, or a refresh of the confirmed subscription, says the payment succeeded.</p> : null}
          {checkoutState === "cancel" ? <p className="mt-2 text-sm">Checkout was cancelled. The current plan is unchanged.</p> : null}
        </div>
        <Button variant="secondary" onClick={() => setAnnual((value) => !value)}>{annual ? "Show monthly" : "Show annual · 2 months free"}</Button>
      </header>
      {subscription.loading ? <Skeleton /> : subscription.data ? (
        <Card className="space-y-2 p-5">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="text-xl">{subscription.data.planName}</h2>
            <Badge tone={subscription.data.loyaltyOperationsAllowed ? "good" : "warn"}>{subscription.data.status}</Badge>
            <Badge>{subscription.data.provider === "mock" ? "Test provider" : "Stripe"}</Badge>
          </div>
          <p className="text-sm text-muted">{subscription.data.message}</p>
          <p className="text-sm">Renews or ends {when(subscription.data.currentPeriodEnd)} · trial ends {when(subscription.data.trialEnd)}</p>
          {subscription.data.pendingPlanCode ? <p className="text-sm">Scheduled change to {subscription.data.pendingPlanCode} ({subscription.data.pendingInterval}) at the period end. Existing programs, locations, and employees stay until you disable the ones over the new limit.</p> : null}
          {subscription.data.renewalPaymentOutstanding ? <ErrorNote message="A renewal payment is outstanding. Loyalty operations stay suspended until payment is confirmed." /> : null}
          <div className="flex flex-wrap gap-2 pt-2">
            <Button variant="secondary" onClick={() => { void call<{ url: string }>(session, setSession, "/api/v1/billing/portal", { method: "POST" }).then((result) => window.location.assign(result.url)).catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Portal is unavailable")) }}>Payment method and invoices</Button>
            <Button variant="ghost" onClick={() => { void call(session, setSession, "/api/v1/billing/cancel", { method: "POST" }).then(() => subscription.reload()) }}>Cancel at period end</Button>
            <Button variant="ghost" onClick={() => { void call(session, setSession, "/api/v1/billing/reactivate", { method: "POST" }).then(() => subscription.reload()) }}>Keep subscription</Button>
          </div>
        </Card>
      ) : <ErrorNote message={subscription.error || "Subscription unavailable"} />}
      {usage.data?.limitsResolutionRequired ? <ErrorNote message="This business is over a plan limit. Disable extra programs or locations. TAZA does not delete them." /> : null}
      {usage.data ? <p className="text-sm text-muted">Programs {usage.data.programs.used}/{usage.data.programs.limit} · Employees {usage.data.employees.used}/{usage.data.employees.limit} · Locations {usage.data.locations.used}/{usage.data.locations.limit} · Wallet updates this month {usage.data.walletUpdatesThisMonth.used}/{usage.data.walletUpdatesThisMonth.limit}</p> : null}
      {error ? <ErrorNote message={error} /> : null}
      {notice ? <SuccessNote message={notice} /> : null}
      <div className="grid gap-4 lg:grid-cols-3">
        {plans.data?.map((plan) => (
          <Card key={plan.code} className="flex flex-col p-5">
            <h2 className="text-xl">{plan.name}</h2>
            <p className="mt-2 font-display text-3xl">{money(annual ? plan.yearlyPriceMinor : plan.monthlyPriceMinor, plan.currency)}</p>
            <p className="text-xs text-muted">{annual ? "per year" : "per month"} · {plan.trialDays}-day trial on first checkout</p>
            <p className="mt-3 flex-1 text-sm text-muted">{plan.description}</p>
            <Button className="mt-4" onClick={() => void checkout(plan.code)}>{subscription.data?.planCode === plan.code ? "Current plan" : "Choose"}</Button>
          </Card>
        ))}
      </div>
      <Card className="p-5">
        <h2 className="text-lg">Invoices</h2>
        {invoices.data?.length ? invoices.data.map((invoice) => (
          <p key={invoice.id} className="mt-2 text-sm">{when(invoice.createdAt)} · {invoice.status} · {money(invoice.amountDueMinor, invoice.currency)} {invoice.hostedInvoiceUrl ? <a className="underline" href={invoice.hostedInvoiceUrl}>Open</a> : null}</p>
        )) : <p className="mt-2 text-sm text-muted">No invoices yet.</p>}
      </Card>
      <BillingProfile />
    </div>
  )
}

function BillingProfile() {
  const { session, setSession } = useAuth()
  const [notice, setNotice] = useState<string | null>(null)
  if (!session) return null
  return (
    <Card className="p-5">
      <h2 className="text-lg">Billing details</h2>
      <form className="mt-3 grid gap-3 md:grid-cols-3" onSubmit={(event) => {
        event.preventDefault()
        const form = new FormData(event.currentTarget)
        void call(session, setSession, "/api/v1/billing/profile", { method: "PATCH", body: JSON.stringify({ legalName: form.get("legalName"), billingEmail: form.get("billingEmail"), taxId: form.get("taxId") }) })
          .then(() => setNotice("Billing details saved."))
      }}>
        <Field label="Legal name"><input className={inputClass} name="legalName" /></Field>
        <Field label="Billing email"><input className={inputClass} name="billingEmail" type="email" /></Field>
        <Field label="Tax ID"><input className={inputClass} name="taxId" /></Field>
        <div className="md:col-span-3"><Button>Save billing details</Button></div>
      </form>
      {notice ? <div className="mt-3"><SuccessNote message={notice} /></div> : null}
      <p className="mt-3 text-xs text-muted">With Stripe configured, the tax ID is stored for the merchant profile and collected again by Stripe Checkout. It is not a substitute for tax advice.</p>
    </Card>
  )
}

export function MockCheckoutPage() {
  const { session, setSession } = useAuth()
  const [params] = useSearchParams()
  const sessionId = params.get("session") ?? ""
  const [message, setMessage] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  if (!session) return null
  return (
    <Card className="space-y-4 p-6">
      <Badge tone="warn">Local test provider</Badge>
      <h1 className="text-3xl">Confirm test subscription</h1>
      <p className="text-sm text-muted">This screen exists only when the API has no Stripe secret key. It is not a payment. Production refuses to start with this provider. Opening the success URL without confirming here does not activate a plan.</p>
      <p className="font-mono text-xs">{sessionId || "Missing session"}</p>
      {message ? <SuccessNote message={message} /> : null}
      {error ? <ErrorNote message={error} /> : null}
      <Button disabled={!sessionId} onClick={() => {
        void call<{ message: string }>(session, setSession, "/api/v1/billing/mock/confirm", { method: "POST", body: JSON.stringify({ sessionId }) })
          .then((result) => setMessage(result.message))
          .catch((caught: unknown) => setError(caught instanceof Error ? caught.message : "Confirmation failed"))
      }}>Confirm test subscription</Button>
    </Card>
  )
}

export function SettingsPage() {
  const { session, setSession } = useAuth()
  const business = useLoad<{ name: string; supportEmail: string | null; timezone: string; currency: string; brandColor: string | null }>("/api/v1/business")
  const [notice, setNotice] = useState<string | null>(null)
  if (!session) return null
  if (business.loading) return <Skeleton />
  if (!business.data) return <ErrorNote message={business.error || "Business settings unavailable"} />
  return (
    <div className="space-y-4">
      <h1 className="text-3xl">Settings</h1>
      <Card className="p-5">
        <form className="grid gap-3 md:grid-cols-2" onSubmit={(event) => {
          event.preventDefault()
          const form = new FormData(event.currentTarget)
          void call(session, setSession, "/api/v1/business", { method: "PATCH", body: JSON.stringify({ name: form.get("name"), supportEmail: form.get("supportEmail"), brandColor: form.get("brandColor") }) })
            .then(() => setNotice("Settings saved."))
        }}>
          <Field label="Business name"><input className={inputClass} name="name" defaultValue={business.data.name} /></Field>
          <Field label="Support email"><input className={inputClass} name="supportEmail" defaultValue={business.data.supportEmail ?? ""} /></Field>
          <Field label="Brand color"><input className={inputClass} name="brandColor" defaultValue={business.data.brandColor ?? "#183D35"} /></Field>
          <p className="text-sm text-muted">Timezone {business.data.timezone}. Daily stamp limits use this timezone. Currency {business.data.currency}.</p>
          <div className="md:col-span-2"><Button>Save</Button></div>
        </form>
        {notice ? <div className="mt-3"><SuccessNote message={notice} /></div> : null}
      </Card>
    </div>
  )
}

export function HelpPage() {
  const { session, setSession } = useAuth()
  const notes = useLoad<{ id: string; title: string; body: string; readAt: string | null }[]>("/api/v1/notifications")
  const [sent, setSent] = useState(false)
  if (!session) return null
  return (
    <div className="space-y-5">
      <h1 className="text-3xl">Help Center</h1>
      <Card className="space-y-2 p-5 text-sm text-muted">
        <p>Customers join from a link or QR code. They do not install an app.</p>
        <p>Employees scan that code in TAZA Business. The server checks the staff member, the business, and the subscription before a stamp is stored.</p>
        <p>Wallet updates are queued after the stamp. A wallet failure does not remove the stamp.</p>
        <p>Email support is included on every plan. Priority support is a Business plan entitlement and still depends on your support process.</p>
      </Card>
      <Card className="p-5">
        <h2 className="text-lg">Contact support</h2>
        {sent ? <div className="mt-3"><SuccessNote message="Support case opened." /></div> : (
          <form className="mt-3 space-y-3" onSubmit={(event) => {
            event.preventDefault()
            const form = new FormData(event.currentTarget)
            void call(session, setSession, "/api/v1/support/cases", { method: "POST", body: JSON.stringify({ subject: form.get("subject"), body: form.get("body") }) }).then(() => setSent(true))
          }}>
            <Field label="Subject"><input className={inputClass} name="subject" required /></Field>
            <Field label="Message"><textarea className={inputClass} name="body" required rows={4} /></Field>
            <Button>Send</Button>
          </form>
        )}
      </Card>
      <div>
        <h2 className="text-lg">Notifications</h2>
        {notes.loading ? <Skeleton /> : notes.data?.length ? notes.data.map((note) => (
          <Card key={note.id} className="mt-2 p-4">
            <p className="font-medium">{note.title}</p>
            <p className="text-sm text-muted">{note.body}</p>
            {!note.readAt ? <button className="mt-2 text-xs underline" type="button" onClick={() => { void call(session, setSession, `/api/v1/notifications/${note.id}/read`, { method: "POST" }).then(() => notes.reload()) }}>Mark read</button> : null}
          </Card>
        )) : <Empty title="No notifications" body="Billing and wallet notices for your user appear here." />}
      </div>
    </div>
  )
}
