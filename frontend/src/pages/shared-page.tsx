import { useQuery } from "@tanstack/react-query"
import { Navigate, useLocation, useParams } from "react-router"

import { currentUserQuery } from "@/api/auth"
import { ApiError } from "@/api/client"
import { SharedFolder } from "@/components/shared/shared-folder"
import { SharedList } from "@/components/shared/shared-list"
import { useMessages } from "@/locales/use-messages"

export function SharedPage() {
  const messages = useMessages()
  const location = useLocation()
  const params = useParams()
  const user = useQuery(currentUserQuery)

  if (user.error instanceof ApiError && user.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (user.isPending) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (!user.data) {
    return (
      <p className="text-sm text-muted-foreground">
        {messages.couldNotLoadShared}
      </p>
    )
  }

  if (user.data.emailConfirmedAt === null) {
    return (
      <div className="flex flex-col gap-3">
        <h1 className="text-xl font-medium tracking-tight">
          {messages.sharedWithMe}
        </h1>
        <p>{messages.confirmEmailToOpenShared}</p>
      </div>
    )
  }

  if (params.rootId === undefined) {
    return <SharedList />
  }

  return <SharedFolder rootId={params.rootId} extra={params["*"]} />
}
