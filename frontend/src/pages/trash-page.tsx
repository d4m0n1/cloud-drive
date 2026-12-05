import { useQuery } from "@tanstack/react-query"
import { Navigate, useLocation } from "react-router"

import { ApiError } from "@/api/client"
import { trashQuery } from "@/api/trash"
import { TrashView } from "@/components/trash/trash-view"
import { useMessages } from "@/locales/use-messages"

export function TrashPage() {
  const messages = useMessages()
  const location = useLocation()
  const trash = useQuery(trashQuery)

  if (trash.error instanceof ApiError && trash.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (trash.isPending) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (!trash.data) {
    return (
      <p className="text-sm text-muted-foreground">
        {messages.couldNotLoadTrash}
      </p>
    )
  }

  return <TrashView items={trash.data.items} />
}
