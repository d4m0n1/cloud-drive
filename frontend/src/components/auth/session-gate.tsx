import { useQuery } from "@tanstack/react-query"
import type { ReactNode } from "react"
import { Navigate, Outlet, useLocation } from "react-router"

import { currentUserQuery } from "@/api/auth"
import { ApiError } from "@/api/client"
import { useMessages } from "@/locales/use-messages"

export function RequireAuth() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)
  const location = useLocation()

  if (user.isPending) {
    return (
      <p className="p-6 text-sm text-muted-foreground">{messages.loading}</p>
    )
  }

  if (user.error instanceof ApiError && user.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (!user.data) {
    return (
      <p className="p-6 text-sm text-muted-foreground">
        {messages.couldNotLoadAccount}
      </p>
    )
  }

  return <Outlet />
}

export function GuestOnly({ children }: { children: ReactNode }) {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)

  if (user.isPending) {
    return (
      <p className="p-6 text-sm text-muted-foreground">{messages.loading}</p>
    )
  }

  if (user.data) {
    return <Navigate to="/disk" replace />
  }

  return children
}
