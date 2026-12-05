import { useQuery, useQueryClient } from "@tanstack/react-query"
import { Share2 } from "lucide-react"
import { useState } from "react"
import { Navigate, useLocation, useNavigate } from "react-router"

import { ApiError } from "@/api/client"
import {
  asDriveNode,
  removeShared,
  sharedDownload,
  sharedListQuery,
  sharedPreview,
  type SharedItem,
} from "@/api/sharing"
import { FilePreviewDialog } from "@/components/drive/file-preview-dialog"
import { NodeIcon } from "@/components/drive/node-icon"
import { AccessMenu } from "@/components/share/access-menu"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { useToast } from "@/components/toaster"
import { driveError } from "@/lib/drive-error"
import { formatDateTime } from "@/lib/format-date"
import { startDownload } from "@/lib/start-download"
import { useLocale, useMessages } from "@/locales/use-messages"

export function SharedList() {
  const messages = useMessages()
  const locale = useLocale()
  const location = useLocation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const list = useQuery(sharedListQuery)
  const [menuId, setMenuId] = useState<string | null>(null)
  const [previewId, setPreviewId] = useState<string | null>(null)
  const [removeItem, setRemoveItem] = useState<SharedItem | null>(null)
  const [pending, setPending] = useState(false)
  const coarse = window.matchMedia("(pointer: coarse)").matches

  if (list.error instanceof ApiError && list.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (list.isPending) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (!list.data) {
    return (
      <p className="text-sm text-muted-foreground">
        {list.error instanceof ApiError && list.error.status === 403
          ? messages.confirmEmailToOpenShared
          : messages.couldNotLoadShared}
      </p>
    )
  }

  const items = list.data.items
  const files = items.filter((item) => item.type === "FILE").map(asDriveNode)
  const preview = files.find((file) => file.id === previewId) ?? null

  function openItem(item: SharedItem) {
    if (item.type === "FOLDER") {
      navigate(`/shared/${item.id}`)
      return
    }
    setPreviewId(item.id)
  }

  function download(id: string) {
    sharedDownload(id)
      .then((result) => {
        startDownload(result.downloadUrl)
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  function confirmRemove() {
    if (removeItem === null || pending) {
      return
    }
    const item = removeItem
    setPending(true)
    removeShared(item.id)
      .then(async () => {
        await queryClient.invalidateQueries({
          queryKey: sharedListQuery.queryKey,
        })
        setPreviewId((current) => (current === item.id ? null : current))
        setRemoveItem(null)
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
      <h1 className="text-xl font-medium tracking-tight">
        {messages.sharedWithMe}
      </h1>
      {items.length === 0 ? (
        <div className="flex flex-1 flex-col items-center justify-center gap-3 py-16 text-center">
          <Share2 className="size-12 text-muted-foreground" />
          <p>{messages.sharedEmpty}</p>
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[20rem] text-sm">
            <thead className="text-left text-muted-foreground">
              <tr className="border-b">
                <th className="px-2 py-2 font-medium">{messages.nameColumn}</th>
                <th className="hidden px-2 py-2 font-medium sm:table-cell">
                  {messages.ownerColumn}
                </th>
                <th className="hidden w-44 px-2 py-2 font-medium md:table-cell">
                  {messages.grantedColumn}
                </th>
                <th className="w-12 px-2 py-2">
                  <span className="sr-only">{messages.objectActions}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((item) => (
                <tr
                  key={item.id}
                  className="border-b"
                  onDoubleClick={() => {
                    openItem(item)
                  }}
                  onClick={() => {
                    if (coarse) {
                      openItem(item)
                    }
                  }}
                  onContextMenu={(event) => {
                    event.preventDefault()
                    setMenuId(item.id)
                  }}
                >
                  <td className="px-2 py-2">
                    <span className="flex min-w-0 items-center gap-2">
                      <NodeIcon node={asDriveNode(item)} />
                      <span className="truncate">{item.name}</span>
                    </span>
                  </td>
                  <td className="hidden px-2 py-2 text-muted-foreground sm:table-cell">
                    {item.ownerNickname}
                  </td>
                  <td className="hidden px-2 py-2 text-muted-foreground md:table-cell">
                    {formatDateTime(item.grantedAt, locale)}
                  </td>
                  <td className="px-2 py-2 text-right">
                    <AccessMenu
                      open={menuId === item.id}
                      onOpenChange={(open) => {
                        setMenuId(open ? item.id : null)
                      }}
                      onOpen={() => {
                        openItem(item)
                      }}
                      onDownload={
                        item.type === "FILE"
                          ? () => {
                              download(item.id)
                            }
                          : undefined
                      }
                      onRemove={() => {
                        setRemoveItem(item)
                      }}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {preview ? (
        <FilePreviewDialog
          node={preview}
          files={files}
          location={messages.sharedWithMe}
          loadPreview={sharedPreview}
          previewScope="shared"
          onClose={() => {
            setPreviewId(null)
          }}
          onSelect={setPreviewId}
          onDownload={() => {
            download(preview.id)
          }}
        />
      ) : null}
      {removeItem ? (
        <ConfirmDialog
          title={messages.removeFromListTitle}
          description={messages.removeFromListBody.replace(
            "{name}",
            removeItem.name
          )}
          confirmLabel={messages.removeFromList}
          pending={pending}
          onClose={() => {
            if (!pending) {
              setRemoveItem(null)
            }
          }}
          onConfirm={confirmRemove}
        />
      ) : null}
    </div>
  )
}
