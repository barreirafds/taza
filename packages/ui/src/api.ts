export type ApiFailure = Error & { status?: number; code?: string; details?: Record<string, unknown> }

export type AuthResult = {
  accessToken: string
  refreshToken: string
  expiresInSeconds: number
  user: { id: string; email: string; fullName: string; platformRole: string }
  memberships: { businessId: string; businessName: string; slug: string; role: string }[]
}

const base = () => (import.meta.env.VITE_API_URL || "http://localhost:8080").replace(/\/$/, "")

export async function api<T>(path: string, init: RequestInit & { token?: string; businessId?: string | null } = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body && !(init.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json")
  }
  if (init.token) headers.set("Authorization", `Bearer ${init.token}`)
  if (init.businessId) headers.set("X-Business-Id", init.businessId)
  const response = await fetch(`${base()}${path}`, { ...init, headers })
  if (response.status === 204) return undefined as T
  const text = await response.text()
  const data = text ? JSON.parse(text) as { error?: { code?: string; message?: string; details?: Record<string, unknown> } } : null
  if (!response.ok) {
    const error = new Error(data?.error?.message || "Request failed") as ApiFailure
    error.status = response.status
    error.code = data?.error?.code
    error.details = data?.error?.details
    throw error
  }
  return data as T
}

export async function authed<T>(path: string, session: { accessToken: string; refreshToken: string; businessId?: string | null }, init: RequestInit = {}, persist?: (next: AuthResult) => void): Promise<T> {
  try {
    return await api<T>(path, { ...init, token: session.accessToken, businessId: session.businessId })
  } catch (error) {
    const failure = error as ApiFailure
    if (failure.status !== 401 || !session.refreshToken) throw error
    const next = await api<AuthResult>("/api/v1/auth/refresh", {
      method: "POST",
      body: JSON.stringify({ refreshToken: session.refreshToken }),
    })
    persist?.(next)
    return api<T>(path, { ...init, token: next.accessToken, businessId: session.businessId })
  }
}
