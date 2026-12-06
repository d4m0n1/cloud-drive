import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"

import {
  logoutAll,
  revokeSession,
  sessionsQuery,
  type DeviceSession,
} from "@/api/auth"
import { ApiError } from "@/api/client"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { SettingsSection } from "@/components/settings/settings-section"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { clientLabel } from "@/lib/client-label"
import { formatDateTime } from "@/lib/format-date"
import { useLocale, useMessages } from "@/locales/use-messages"

export function DevicesSection() {
  const messages = useMessages()
  const sessions = useQuery(sessionsQuery)

  return (
    <SettingsSection title={messages.devices}>
      {sessions.isPending ? (
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      ) : sessions.isError ? (
        <p className="text-sm text-destructive">
          {messages.couldNotLoadDevices}
        </p>
      ) : (
        <DeviceList sessions={sessions.data ?? []} />
      )}
    </SettingsSection>
  )
}

function DeviceList({ sessions }: { sessions: DeviceSession[] }) {
  const messages = useMessages()
  const locale = useLocale()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const [confirmAll, setConfirmAll] = useState(false)
  const [pendingId, setPendingId] = useState<string | null>(null)

  function leaveThisDevice() {
    toast({ title: messages.signedOut, variant: "success" })
    queryClient.clear()
  }

  function signOut(session: DeviceSession) {
    setPendingId(session.id)
    revokeSession(session.id)
      .then(async () => {
        if (session.current) {
          leaveThisDevice()
          return
        }
        await queryClient.invalidateQueries({
          queryKey: sessionsQuery.queryKey,
        })
        toast({ title: messages.deviceSignedOut, variant: "success" })
      })
      .catch(async (error: unknown) => {
        if (error instanceof ApiError && error.status === 404) {
          await queryClient.invalidateQueries({
            queryKey: sessionsQuery.queryKey,
          })
        }
        toast({ title: messages.signOutFailed, variant: "error" })
      })
      .finally(() => {
        setPendingId(null)
      })
  }

  const signOutEverywhere = useMutation({
    mutationFn: logoutAll,
    onSuccess: () => {
      setConfirmAll(false)
      leaveThisDevice()
    },
    onError: () => {
      toast({ title: messages.signOutFailed, variant: "error" })
    },
  })

  return (
    <div className="flex flex-col gap-4">
      <ul className="flex flex-col divide-y rounded-lg border">
        {sessions.map((session) => (
          <li
            key={session.id}
            className="flex flex-wrap items-center justify-between gap-3 px-3 py-3"
          >
            <div className="min-w-0">
              <p className="flex flex-wrap items-center gap-2 text-sm">
                <span className="font-medium">
                  {clientLabel(session.userAgent, messages.unknownDevice)}
                </span>
                {session.current ? (
                  <span className="rounded-md bg-muted px-1.5 py-0.5 text-xs text-muted-foreground">
                    {messages.thisDevice}
                  </span>
                ) : null}
              </p>
              <p className="text-xs text-muted-foreground">
                {session.ip}
                {" · "}
                {messages.lastActivity}
                {": "}
                {formatDateTime(session.lastSeenAt, locale)}
              </p>
            </div>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={pendingId === session.id || signOutEverywhere.isPending}
              onClick={() => {
                signOut(session)
              }}
            >
              {messages.signOut}
            </Button>
          </li>
        ))}
      </ul>
      <Button
        type="button"
        variant="outline"
        className="self-start"
        disabled={signOutEverywhere.isPending}
        onClick={() => {
          setConfirmAll(true)
        }}
      >
        {messages.signOutAll}
      </Button>
      {confirmAll ? (
        <ConfirmDialog
          title={messages.signOutAllTitle}
          description={messages.signOutAllBody}
          confirmLabel={messages.signOutAll}
          pending={signOutEverywhere.isPending}
          onClose={() => {
            setConfirmAll(false)
          }}
          onConfirm={() => {
            signOutEverywhere.mutate()
          }}
        />
      ) : null}
    </div>
  )
}
