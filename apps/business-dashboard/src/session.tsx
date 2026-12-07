import { createContext, useContext, useMemo, useState, type ReactNode } from "react"
import type { AuthResult } from "@taza/ui/api"

const KEY = "taza-business-session"

export type Session = AuthResult & { businessId: string | null }

type Store = {
  session: Session | null
  setSession: (next: AuthResult | null, businessId?: string | null) => void
}

const SessionContext = createContext<Store | null>(null)

function read(): Session | null {
  const raw = localStorage.getItem(KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as Session
  } catch {
    return null
  }
}

export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, set] = useState<Session | null>(read)
  const value = useMemo<Store>(() => ({
    session,
    setSession: (next, businessId) => {
      if (!next) {
        localStorage.removeItem(KEY)
        set(null)
        return
      }
      const stored: Session = {
        ...next,
        businessId: businessId === undefined ? (next.memberships[0]?.businessId ?? null) : businessId,
      }
      if (businessId === undefined && session?.user.id === next.user.id && session.businessId) {
        stored.businessId = session.businessId
      }
      localStorage.setItem(KEY, JSON.stringify(stored))
      set(stored)
    },
  }), [session])
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}

export function useAuth() {
  const value = useContext(SessionContext)
  if (!value) throw new Error("Session provider is missing")
  return value
}
