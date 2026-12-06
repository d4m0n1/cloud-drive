import { useQuery, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"

import { ApiError } from "@/api/client"
import {
  deleteGrant,
  deleteLink,
  sharingOverviewQuery,
  type SharingOverview,
} from "@/api/sharing"
import { NodeIcon } from "@/components/drive/node-icon"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { SettingsSection } from "@/components/settings/settings-section"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { driveError } from "@/lib/drive-error"
import { formatDateTime } from "@/lib/format-date"
import { useLocale, useMessages } from "@/locales/use-messages"

type AccessRow = {
  key: string
  nodeId: string
  name: string
  nodeType: "FOLDER" | "FILE"
  createdAt: string
} & ({ kind: "link" } | { kind: "user"; grantId: string; recipient: string })

export function AccessSection({ confirmed }: { confirmed: boolean }) {
  const messages = useMessages()

  return (
    <SettingsSection title={messages.issuedAccess}>
      {confirmed ? (
        <AccessList />
      ) : (
        <p className="text-sm text-muted-foreground">
          {messages.confirmEmailToShare}
        </p>
      )}
    </SettingsSection>
  )
}

function AccessList() {
  const messages = useMessages()
  const overview = useQuery(sharingOverviewQuery)

  if (overview.isPending) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (overview.isError || !overview.data) {
    return (
      <p className="text-sm text-destructive">{messages.couldNotLoadAccess}</p>
    )
  }

  const rows = accessRows(overview.data, messages.myDrive)
  if (rows.length === 0) {
    return (
      <p className="text-sm text-muted-foreground">{messages.noIssuedAccess}</p>
    )
  }

  return <AccessRows rows={rows} />
}

function AccessRows({ rows }: { rows: AccessRow[] }) {
  const messages = useMessages()
  const locale = useLocale()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const [pending, setPending] = useState(false)
  const [target, setTarget] = useState<AccessRow | null>(null)

  function refresh() {
    return Promise.all([
      queryClient.invalidateQueries({ queryKey: ["nodes"] }),
      queryClient.invalidateQueries({
        queryKey: sharingOverviewQuery.queryKey,
      }),
    ])
  }

  function remove() {
    if (target === null || pending) {
      return
    }
    const row = target
    setPending(true)
    const request =
      row.kind === "link"
        ? deleteLink(row.nodeId)
        : deleteGrant(row.nodeId, row.grantId)
    request
      .then(async () => {
        await refresh()
        setTarget(null)
      })
      .catch(async (error: unknown) => {
        if (error instanceof ApiError && error.status === 404) {
          await refresh()
          setTarget(null)
          return
        }
        toast({ title: driveError(error, messages), variant: "error" })
      })
      .finally(() => {
        setPending(false)
      })
  }

  return (
    <>
      <ul className="flex flex-col divide-y rounded-lg border">
        {rows.map((row) => (
          <li
            key={row.key}
            className="flex flex-wrap items-center justify-between gap-3 px-3 py-3"
          >
            <div className="min-w-0">
              <p className="flex min-w-0 items-center gap-2 text-sm">
                <NodeIcon node={{ type: row.nodeType, contentType: null }} />
                <span className="truncate font-medium">{row.name}</span>
              </p>
              <p className="text-xs text-muted-foreground">
                {row.kind === "link"
                  ? messages.accessByLink
                  : messages.accessUser}
                {" · "}
                {row.kind === "link" ? messages.anyoneWithLink : row.recipient}
                {" · "}
                {formatDateTime(row.createdAt, locale)}
              </p>
            </div>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={pending}
              onClick={() => {
                setTarget(row)
              }}
            >
              {messages.removeAccess}
            </Button>
          </li>
        ))}
      </ul>
      {target ? (
        <ConfirmDialog
          title={
            target.kind === "link"
              ? messages.disableLinkTitle
              : messages.revokeAccessTitle
          }
          description={
            target.kind === "link"
              ? messages.disableLinkBody
              : messages.revokeAccessBody.replace("{name}", target.recipient)
          }
          confirmLabel={messages.removeAccess}
          pending={pending}
          onClose={() => {
            if (!pending) {
              setTarget(null)
            }
          }}
          onConfirm={remove}
        />
      ) : null}
    </>
  )
}

function accessRows(overview: SharingOverview, rootName: string): AccessRow[] {
  const links: AccessRow[] = overview.links.map((link) => ({
    key: `link:${link.nodeId}`,
    nodeId: link.nodeId,
    name: link.nodeName.trim().length === 0 ? rootName : link.nodeName,
    nodeType: link.nodeType,
    kind: "link",
    createdAt: link.createdAt,
  }))
  const grants: AccessRow[] = overview.grants.map((grant) => ({
    key: `grant:${grant.id}`,
    nodeId: grant.nodeId,
    name: grant.nodeName.trim().length === 0 ? rootName : grant.nodeName,
    nodeType: grant.nodeType,
    kind: "user",
    recipient: grant.granteeNickname ?? grant.granteeEmail ?? "—",
    createdAt: grant.createdAt,
    grantId: grant.id,
  }))

  return [...links, ...grants].sort((left, right) =>
    right.createdAt.localeCompare(left.createdAt)
  )
}
