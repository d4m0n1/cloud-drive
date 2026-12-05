import { useQuery, useQueryClient } from "@tanstack/react-query"
import { useEffect, useRef, useState } from "react"
import { Link } from "react-router"

import {
  confirmToken,
  currentUserQuery,
  type ConfirmationResult,
} from "@/api/auth"
import { AuthScreen } from "@/components/auth/auth-screen"
import { Button } from "@/components/ui/button"
import { readHashToken } from "@/lib/return-to"
import { useMessages } from "@/locales/use-messages"

type Phase =
  | { status: "loading" }
  | { status: "done"; result: ConfirmationResult }
  | { status: "failed" }

export function ConfirmPage() {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const user = useQuery(currentUserQuery)
  const [token] = useState(readHashToken)
  const [phase, setPhase] = useState<Phase>(
    token === null
      ? { status: "done", result: "invalid" }
      : { status: "loading" }
  )
  const started = useRef(false)

  useEffect(() => {
    if (token === null || user.isPending || started.current) {
      return
    }
    started.current = true

    confirmToken(token)
      .then((result) => {
        setPhase({ status: "done", result })
        if (result === "deletion") {
          queryClient.clear()
          return
        }
        if (result !== "invalid") {
          void queryClient.invalidateQueries({
            queryKey: currentUserQuery.queryKey,
          })
        }
      })
      .catch(() => {
        setPhase({ status: "failed" })
      })
  }, [queryClient, token, user.isPending])

  const title = messages.confirmation

  if (phase.status === "loading") {
    return (
      <AuthScreen title={title}>
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      </AuthScreen>
    )
  }

  if (phase.status === "failed") {
    return (
      <AuthScreen title={title}>
        <p className="text-sm">{messages.requestFailed}</p>
      </AuthScreen>
    )
  }

  if (phase.result === "invalid") {
    return (
      <AuthScreen title={title}>
        <p className="text-sm">{messages.resetLinkInvalid}</p>
        <p className="text-sm text-muted-foreground">{messages.signInHint}</p>
        <Button asChild>
          <Link to="/login">{messages.signIn}</Link>
        </Button>
      </AuthScreen>
    )
  }

  if (phase.result === "already-used") {
    return (
      <AuthScreen title={title}>
        <p className="text-sm">{messages.linkAlreadyUsed}</p>
        <Button asChild>
          <Link to="/disk">{messages.goToDrive}</Link>
        </Button>
      </AuthScreen>
    )
  }

  if (phase.result === "deletion") {
    return (
      <AuthScreen title={messages.accountDeleted}>
        <p className="text-sm">{messages.accountDeleted}</p>
        <Button asChild>
          <Link to="/">{messages.home}</Link>
        </Button>
      </AuthScreen>
    )
  }

  const success =
    phase.result === "password"
      ? messages.passwordChangeConfirmed
      : phase.result === "email-change"
        ? messages.emailChangeConfirmed
        : messages.emailConfirmed

  return (
    <AuthScreen title={success}>
      <p className="text-sm">{success}</p>
      <Button asChild>
        <Link to="/disk">{messages.goToDrive}</Link>
      </Button>
    </AuthScreen>
  )
}
