import { useQuery, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"

import { currentUserQuery } from "@/api/auth"
import { ApiError } from "@/api/client"
import type { DriveNode } from "@/api/nodes"
import {
  createGrant,
  createLink,
  deleteGrant,
  deleteLink,
  grantsQuery,
  linkQuery,
  type Grant,
} from "@/api/sharing"
import { ResendConfirmationButton } from "@/components/auth/resend-confirmation-button"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { driveError } from "@/lib/drive-error"
import { cn } from "@/lib/utils"
import { useMessages } from "@/locales/use-messages"

export function ShareDialog({
  node,
  onClose,
  onChanged,
}: {
  node: DriveNode
  onClose: () => void
  onChanged: () => void
}) {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const user = useQuery(currentUserQuery)
  const confirmed = user.data?.emailConfirmedAt != null
  const link = useQuery({ ...linkQuery(node.id), enabled: confirmed })
  const grants = useQuery({ ...grantsQuery(node.id), enabled: confirmed })
  const [recipient, setRecipient] = useState("")
  const [grantError, setGrantError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [confirm, setConfirm] = useState<
    { kind: "link" } | { kind: "grant"; grant: Grant } | null
  >(null)

  const loading =
    user.isPending || (confirmed && (link.isPending || grants.isPending))
  const failed = !loading && (!user.data || link.isError || grants.isError)

  function fail(error: unknown) {
    toast({ title: driveError(error, messages), variant: "error" })
  }

  function enableLink() {
    setBusy(true)
    createLink(node.id)
      .then((created) => {
        queryClient.setQueryData(linkQuery(node.id).queryKey, created)
        onChanged()
      })
      .catch(fail)
      .finally(() => {
        setBusy(false)
      })
  }

  function disableLink() {
    setBusy(true)
    deleteLink(node.id)
      .then(() => {
        queryClient.setQueryData(linkQuery(node.id).queryKey, null)
        onChanged()
        setConfirm(null)
      })
      .catch((error: unknown) => {
        if (error instanceof ApiError && error.status === 404) {
          queryClient.setQueryData(linkQuery(node.id).queryKey, null)
          onChanged()
          setConfirm(null)
          return
        }
        fail(error)
      })
      .finally(() => {
        setBusy(false)
      })
  }

  function revoke(grant: Grant) {
    setBusy(true)
    deleteGrant(node.id, grant.id)
      .then(async () => {
        await queryClient.invalidateQueries({
          queryKey: grantsQuery(node.id).queryKey,
        })
        onChanged()
        setConfirm(null)
      })
      .catch(fail)
      .finally(() => {
        setBusy(false)
      })
  }

  function submitGrant() {
    const value = recipient.trim()
    if (value.length === 0 || busy) {
      return
    }
    setBusy(true)
    setGrantError(null)
    createGrant(node.id, value)
      .then(async () => {
        setRecipient("")
        await queryClient.invalidateQueries({
          queryKey: grantsQuery(node.id).queryKey,
        })
        onChanged()
      })
      .catch((error: unknown) => {
        setGrantError(driveError(error, messages))
      })
      .finally(() => {
        setBusy(false)
      })
  }

  function copyLink(url: string) {
    navigator.clipboard.writeText(url).then(
      () => {
        toast({ title: messages.linkCopied, variant: "success" })
      },
      () => {
        toast({ title: messages.requestFailed, variant: "error" })
      }
    )
  }

  const hint = messages.confirmEmailToShare

  return (
    <>
      <Dialog
        open
        onOpenChange={(open) => {
          if (!open && confirm === null && !busy) {
            onClose()
          }
        }}
      >
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{messages.share}</DialogTitle>
            <DialogDescription className="truncate">
              {node.name}
            </DialogDescription>
          </DialogHeader>
          {loading ? (
            <p className="text-sm text-muted-foreground">{messages.loading}</p>
          ) : null}
          {failed ? (
            <p className="text-sm text-muted-foreground">
              {messages.requestFailed}
            </p>
          ) : null}
          {!loading && !failed && !confirmed && hint ? (
            <div className="flex flex-col items-start gap-3">
              <p>{hint}</p>
              <ResendConfirmationButton />
            </div>
          ) : null}
          {!loading && !failed && confirmed && link.data !== undefined ? (
            <div className="flex flex-col gap-4">
              <div className="flex flex-col gap-3">
                <div className="flex items-center justify-between gap-3">
                  <span id="access-by-link-label">{messages.accessByLink}</span>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={link.data !== null}
                    aria-labelledby="access-by-link-label"
                    disabled={busy}
                    className={cn(
                      "relative h-5 w-9 shrink-0 rounded-full transition-colors disabled:opacity-50",
                      link.data !== null
                        ? "bg-primary"
                        : "bg-muted-foreground/30"
                    )}
                    onClick={() => {
                      if (link.data === null) {
                        enableLink()
                        return
                      }
                      setConfirm({ kind: "link" })
                    }}
                  >
                    <span
                      className={cn(
                        "absolute top-0.5 size-4 rounded-full bg-background transition-transform",
                        link.data !== null ? "translate-x-4" : "translate-x-0.5"
                      )}
                    />
                  </button>
                </div>
                {link.data ? (
                  <div className="flex gap-2">
                    <Input
                      readOnly
                      value={link.data.url}
                      aria-label={messages.accessByLink}
                      onFocus={(event) => {
                        event.currentTarget.select()
                      }}
                    />
                    <Button
                      type="button"
                      variant="outline"
                      onClick={() => {
                        if (link.data) {
                          copyLink(link.data.url)
                        }
                      }}
                    >
                      {messages.copy}
                    </Button>
                  </div>
                ) : null}
              </div>
              <form
                className="flex flex-col gap-2"
                onSubmit={(event) => {
                  event.preventDefault()
                  submitGrant()
                }}
              >
                <Label htmlFor="share-recipient">
                  {messages.emailOrNickname}
                </Label>
                <div className="flex gap-2">
                  <Input
                    id="share-recipient"
                    value={recipient}
                    maxLength={254}
                    autoComplete="off"
                    disabled={busy}
                    onChange={(event) => {
                      setRecipient(event.target.value)
                      setGrantError(null)
                    }}
                  />
                  <Button
                    type="submit"
                    disabled={busy || recipient.trim().length === 0}
                  >
                    {messages.share}
                  </Button>
                </div>
                {grantError ? (
                  <p className="text-sm text-destructive">{grantError}</p>
                ) : null}
              </form>
              {grants.data && grants.data.length > 0 ? (
                <ul className="flex flex-col divide-y">
                  {grants.data.map((grant) => (
                    <li
                      key={grant.id}
                      className="flex items-center justify-between gap-2 py-1"
                    >
                      <span className="truncate">
                        {grant.recipient ? grant.recipient : "—"}
                      </span>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={busy}
                        onClick={() => {
                          setConfirm({ kind: "grant", grant })
                        }}
                      >
                        {messages.removeAccess}
                      </Button>
                    </li>
                  ))}
                </ul>
              ) : null}
            </div>
          ) : null}
        </DialogContent>
      </Dialog>
      {confirm?.kind === "link" ? (
        <ConfirmDialog
          title={messages.disableLinkTitle}
          description={messages.disableLinkBody}
          confirmLabel={messages.disableLink}
          pending={busy}
          onClose={() => {
            if (!busy) {
              setConfirm(null)
            }
          }}
          onConfirm={disableLink}
        />
      ) : null}
      {confirm?.kind === "grant" ? (
        <ConfirmDialog
          title={messages.revokeAccessTitle}
          description={messages.revokeAccessBody.replace(
            "{name}",
            confirm.grant.recipient ? confirm.grant.recipient : "—"
          )}
          confirmLabel={messages.removeAccess}
          pending={busy}
          onClose={() => {
            if (!busy) {
              setConfirm(null)
            }
          }}
          onConfirm={() => {
            if (confirm.kind === "grant") {
              revoke(confirm.grant)
            }
          }}
        />
      ) : null}
    </>
  )
}
