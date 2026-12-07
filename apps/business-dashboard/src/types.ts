export type FeatureDecision = {
  feature: string
  allowed: boolean
  implemented: boolean
  reason: string
  requiredPlan: string | null
  message: string
}

export type SubscriptionView = {
  planCode: string
  planName: string
  status: string
  providerStatus: string | null
  accessSource: string
  loyaltyOperationsAllowed: boolean
  message: string
  interval: string | null
  trialEnd: string | null
  currentPeriodEnd: string | null
  cancelAtPeriodEnd: boolean
  renewalPaymentOutstanding: boolean
  pendingPlanCode: string | null
  pendingInterval: string | null
  provider: string
}

export type Entitlements = {
  features: FeatureDecision[]
  limits: Record<string, number>
  subscription: SubscriptionView
}

export type Plan = {
  code: string
  name: string
  description: string
  monthlyPriceMinor: number
  yearlyPriceMinor: number
  currency: string
  trialDays: number
}

export type Program = {
  id: string
  name: string
  publicSlug: string
  rewardName: string
  rewardDescription: string | null
  stampsRequired: number
  minPurchaseAmountMinor: number
  currency: string
  maxStampsPerDay: number | null
  resetBehavior: string
  status: string
  welcomeStamps: number
  designJson: string
  terms: string | null
}

export type Customer = {
  id: string
  firstName: string | null
  email: string | null
  publicCode: string
  anonymized: boolean
  createdAt: string
}

export type Usage = {
  programs: { used: number; limit: number }
  employees: { used: number; limit: number }
  locations: { used: number; limit: number }
  walletUpdatesThisMonth: { used: number; limit: number }
  limitsResolutionRequired: boolean
}
