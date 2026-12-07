import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts"
import { ErrorNote, Skeleton } from "@taza/ui/components"
import { money, percent } from "@taza/ui/format"
import { useLoad } from "./data"
import type { Entitlements } from "./types"

type Overview = {
  currency: string
  enrolledCustomers: number
  activeCustomers: number
  newCustomers: number
  visits: number
  stampsIssued: number
  rewardsEarned: number
  rewardsRedeemed: number
  returningCustomerRate: number
  averageVisitsPerCustomer: number
  recordedRevenueMinor: number
  estimatedIncrementalRevenueMinor: number | null
  estimatedIncrementalRevenueNote: string
  series: { day: string; stamps: number }[] | null
}

export function OverviewPage() {
  const entitlements = useLoad<Entitlements>("/api/v1/billing/entitlements")
  const advanced = entitlements.data?.features.find((item) => item.feature === "analytics.advanced")?.allowed
  const overview = useLoad<Overview>(advanced ? "/api/v1/analytics/overview" : "/api/v1/analytics/overview")
  if (overview.loading || entitlements.loading) return <Skeleton className="h-64" />
  if (overview.error || !overview.data) return <ErrorNote message={overview.error || "Overview is unavailable"} onRetry={overview.reload} />
  const data = overview.data
  const metrics = [
    ["Enrolled customers", String(data.enrolledCustomers)],
    ["Active customers", String(data.activeCustomers)],
    ["New customers", String(data.newCustomers)],
    ["Visits", String(data.visits)],
    ["Stamps issued", String(data.stampsIssued)],
    ["Rewards earned", String(data.rewardsEarned)],
    ["Rewards redeemed", String(data.rewardsRedeemed)],
    ["Returning customers", percent(data.returningCustomerRate || 0)],
    ["Average visits", data.averageVisitsPerCustomer.toFixed(1)],
    ["Recorded revenue", money(data.recordedRevenueMinor, data.currency)],
  ]
  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-3xl">Overview</h1>
        <p className="mt-1 text-sm text-muted">Observed activity from the loyalty ledger. This is not an estimate of extra sales caused by the program.</p>
      </header>
      {entitlements.data && !entitlements.data.subscription.loyaltyOperationsAllowed ? (
        <ErrorNote message={entitlements.data.subscription.message || "Loyalty operations are suspended. Billing stays available to the owner."} />
      ) : null}
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
        {metrics.map(([label, value]) => (
          <article key={label} className="rounded-2xl border border-line bg-white p-4 dark:border-white/10 dark:bg-[#16362f]">
            <p className="text-xs uppercase tracking-wide text-muted">{label}</p>
            <p className="mt-2 font-display text-2xl">{value}</p>
          </article>
        ))}
      </div>
      <article className="rounded-2xl border border-line bg-white p-5 dark:border-white/10 dark:bg-[#16362f]">
        <h2 className="text-lg">Estimated incremental revenue</h2>
        <p className="mt-2 text-sm text-muted">{data.estimatedIncrementalRevenueNote}</p>
        <p className="mt-3 font-display text-2xl">{data.estimatedIncrementalRevenueMinor == null ? "Not measured" : money(data.estimatedIncrementalRevenueMinor, data.currency)}</p>
      </article>
      {advanced && data.series && data.series.length > 0 ? (
        <article className="rounded-2xl border border-line bg-white p-5 dark:border-white/10 dark:bg-[#16362f]">
          <h2 className="mb-4 text-lg">Stamps by day</h2>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={data.series}>
                <CartesianGrid stroke="#E9EFEC" vertical={false} />
                <XAxis dataKey="day" tick={{ fontSize: 12 }} />
                <YAxis allowDecimals={false} />
                <Tooltip />
                <Bar dataKey="stamps" fill="#183D35" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </article>
      ) : (
        <p className="text-sm text-muted">Daily charts are part of advanced analytics on Pro and Business.</p>
      )}
    </div>
  )
}
