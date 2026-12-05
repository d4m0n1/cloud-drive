import { useQueryClient } from "@tanstack/react-query"
import { Trash2 } from "lucide-react"
import { useState } from "react"

import { quotaQuery } from "@/api/quota"
import {
  deleteTrashItem,
  emptyTrash,
  restoreTrashItem,
  trashQuery,
  type TrashItem,
} from "@/api/trash"
import { NodeIcon } from "@/components/drive/node-icon"
import { TrashMenu } from "@/components/trash/trash-menu"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { driveError } from "@/lib/drive-error"
import { formatDateTime } from "@/lib/format-date"
import { timeLeft } from "@/lib/trash-time"
import { useLocale, useMessages } from "@/locales/use-messages"

export function TrashView({ items }: { items: TrashItem[] }) {
  const messages = useMessages()
  const locale = useLocale()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const [menuId, setMenuId] = useState<string | null>(null)
  const [confirm, setConfirm] = useState<
    { kind: "item"; item: TrashItem } | { kind: "empty" } | null
  >(null)
  const [pending, setPending] = useState(false)

  function refreshTrash() {
    return queryClient.invalidateQueries({ queryKey: trashQuery.queryKey })
  }

  function restore(item: TrashItem) {
    restoreTrashItem(item.id)
      .then(async () => {
        await refreshTrash()
        await queryClient.invalidateQueries({ queryKey: ["nodes"] })
        toast({ title: messages.restored, variant: "success" })
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  function confirmAction() {
    if (confirm === null || pending) {
      return
    }

    const action =
      confirm.kind === "empty" ? emptyTrash() : deleteTrashItem(confirm.item.id)
    setPending(true)
    action
      .then(async () => {
        await refreshTrash()
        await queryClient.invalidateQueries({ queryKey: quotaQuery.queryKey })
        setConfirm(null)
        toast({
          title:
            confirm.kind === "empty"
              ? messages.trashEmptied
              : messages.deletedPermanently,
          variant: "success",
        })
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
      .finally(() => {
        setPending(false)
      })
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <h1 className="text-xl font-medium tracking-tight">{messages.trash}</h1>
        {items.length > 0 ? (
          <Button
            type="button"
            variant="outline"
            onClick={() => {
              setConfirm({ kind: "empty" })
            }}
          >
            {messages.emptyTrash}
          </Button>
        ) : null}
      </div>
      {items.length === 0 ? (
        <div className="flex flex-1 flex-col items-center justify-center gap-3 py-16 text-center">
          <Trash2 className="size-12 text-muted-foreground" />
          <p>{messages.trashEmpty}</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[20rem] text-sm">
            <thead className="text-left text-muted-foreground">
              <tr className="border-b">
                <th className="px-2 py-2 font-medium">{messages.nameColumn}</th>
                <th className="hidden px-2 py-2 font-medium md:table-cell">
                  {messages.originalPath}
                </th>
                <th className="hidden w-44 px-2 py-2 font-medium sm:table-cell">
                  {messages.deletedColumn}
                </th>
                <th className="w-28 px-2 py-2 font-medium">
                  {messages.timeLeftColumn}
                </th>
                <th className="w-12 px-2 py-2">
                  <span className="sr-only">{messages.objectActions}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr key={item.id} className="border-b last:border-b-0">
                  <td className="px-2 py-2">
                    <span className="flex min-w-0 items-center gap-2">
                      <NodeIcon node={item} />
                      <span className="truncate">{item.name}</span>
                    </span>
                  </td>
                  <td className="hidden max-w-64 truncate px-2 py-2 text-muted-foreground md:table-cell">
                    {trashLocation(item.originalPath, messages.myDrive)}
                  </td>
                  <td className="hidden px-2 py-2 text-muted-foreground sm:table-cell">
                    {formatDateTime(item.trashedAt, locale)}
                  </td>
                  <td className="px-2 py-2 text-muted-foreground">
                    {formatTimeLeft(item.purgeAt, messages)}
                  </td>
                  <td className="px-2 py-2 text-right">
                    <TrashMenu
                      open={menuId === item.id}
                      onOpenChange={(open) => {
                        setMenuId(open ? item.id : null)
                      }}
                      onRestore={() => {
                        restore(item)
                      }}
                      onDelete={() => {
                        setConfirm({ kind: "item", item })
                      }}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {confirm ? (
        <Dialog
          open
          onOpenChange={(open) => {
            if (!open && !pending) {
              setConfirm(null)
            }
          }}
        >
          <DialogContent>
            <DialogHeader>
              <DialogTitle>
                {confirm.kind === "empty"
                  ? messages.confirmEmptyTitle
                  : messages.confirmDeleteTitle}
              </DialogTitle>
              <DialogDescription>
                {confirm.kind === "empty"
                  ? messages.confirmEmptyBody
                  : messages.confirmDeleteBody.replace(
                      "{name}",
                      confirm.item.name
                    )}
              </DialogDescription>
            </DialogHeader>
            <div className="flex justify-end gap-2">
              <Button
                type="button"
                variant="outline"
                disabled={pending}
                onClick={() => {
                  setConfirm(null)
                }}
              >
                {messages.cancel}
              </Button>
              <Button
                type="button"
                variant="destructive"
                disabled={pending}
                onClick={confirmAction}
              >
                {confirm.kind === "empty"
                  ? messages.emptyTrash
                  : messages.deletePermanently}
              </Button>
            </div>
          </DialogContent>
        </Dialog>
      ) : null}
    </div>
  )
}

function trashLocation(path: string, rootLabel: string) {
  if (path.length === 0) {
    return rootLabel
  }

  return `${rootLabel} / ${path.split("/").join(" / ")}`
}

function formatTimeLeft(
  purgeAt: string,
  messages: {
    timeLeftSoon: string
    timeLeftHours: string
    timeLeftDays: string
  }
) {
  const left = timeLeft(purgeAt, Date.now())
  if (left === null) {
    return purgeAt
  }
  if (left.unit === "soon") {
    return messages.timeLeftSoon
  }
  if (left.unit === "hours") {
    return messages.timeLeftHours.replace("{count}", String(left.count))
  }
  return messages.timeLeftDays.replace("{count}", String(left.count))
}
