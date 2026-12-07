import { useCallback, useEffect, useState } from "react"
import { authed, type AuthResult } from "@taza/ui/api"
import { useAuth, type Session } from "./session"

export function useLoad<T>(path: string | null) {
  const { session, setSession } = useAuth()
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(Boolean(path))

  const reload = useCallback(async () => {
    if (!path || !session) return
    setLoading(true)
    try {
      setData(await authed<T>(path, session, {}, (next) => setSession(next)))
      setError(null)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : "Could not load")
    } finally {
      setLoading(false)
    }
  }, [path, session, setSession])

  useEffect(() => {
    void reload()
  }, [reload])

  return { data, error, loading, reload }
}

export function call<T>(session: Session | null, setSession: (next: AuthResult | null, businessId?: string | null) => void, path: string, init?: RequestInit) {
  if (!session) throw new Error("Not signed in")
  return authed<T>(path, session, init, (next) => setSession(next, session.businessId))
}
