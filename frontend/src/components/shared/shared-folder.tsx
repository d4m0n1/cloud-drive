import { useQuery, useQueryClient } from "@tanstack/react-query"
import { FolderOpen } from "lucide-react"
import { useState } from "react"
import { Link, Navigate, useLocation, useNavigate } from "react-router"

import { ApiError } from "@/api/client"
import type { DriveNode } from "@/api/nodes"
import {
  removeShared,
  sharedChildrenQuery,
  sharedDownload,
  sharedListQuery,
  sharedNodeQuery,
  sharedPreview,
} from "@/api/sharing"
import {
  FilePreviewDialog,
  FilePreviewStage,
} from "@/components/drive/file-preview-dialog"
import { NodeIcon } from "@/components/drive/node-icon"
import { AccessMenu } from "@/components/share/access-menu"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { PathNav } from "@/components/share/path-nav"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { driveError } from "@/lib/drive-error"
import { FolderMissing } from "@/lib/disk-path"
import { formatDateTime } from "@/lib/format-date"
import { formatBytes } from "@/lib/format-bytes"
import { startDownload } from "@/lib/start-download"
import { joinPath, pathSegments, walkFolders } from "@/lib/walk-folders"
import { useLocale, useMessages } from "@/locales/use-messages"

export function SharedFolder({
  rootId,
  extra,
}: {
  rootId: string
  extra: string | undefined
}) {
  const messages = useMessages()
  const locale = useLocale()
  const location = useLocation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const segments = pathSegments(extra)
  const root = useQuery(sharedNodeQuery(rootId))
  const rootNode = root.data
  const resolved = useQuery({
    queryKey: ["shared", "resolved", rootId, segments],
    enabled: rootNode !== undefined,
    retry: false,
    queryFn: () => {
      if (rootNode === undefined) {
        throw new Error("Missing shared folder")
      }
      return walkFolders(rootNode, segments, (id) =>
        queryClient.fetchQuery(sharedChildrenQuery(id))
      )
    },
  })
  const folder = resolved.data?.folder
  const children = useQuery({
    ...sharedChildrenQuery(folder?.id ?? "pending"),
    enabled: folder?.type === "FOLDER",
  })
  const [menuId, setMenuId] = useState<string | null>(null)
  const [previewId, setPreviewId] = useState<string | null>(null)
  const [confirmRemove, setConfirmRemove] = useState(false)
  const [pending, setPending] = useState(false)
  const coarse = window.matchMedia("(pointer: coarse)").matches

  if (root.error instanceof ApiError && root.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (root.isPending || (rootNode && resolved.isPending)) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (resolved.error instanceof FolderMissing) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm">{messages.folderMissing}</p>
        <Button asChild>
          <Link to={`/shared/${rootId}`}>
            {rootNode?.name ?? messages.sharedWithMe}
          </Link>
        </Button>
      </div>
    )
  }

  if (!rootNode || root.isError) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm">
          {root.error
            ? driveError(root.error, messages)
            : messages.couldNotLoadShared}
        </p>
        <Button asChild>
          <Link to="/shared">{messages.sharedWithMe}</Link>
        </Button>
      </div>
    )
  }

  if (!resolved.data || resolved.isError) {
    return (
      <p className="text-sm text-muted-foreground">
        {messages.couldNotLoadShared}
      </p>
    )
  }

  const crumbs = resolved.data.crumbs
  const base = `/shared/${rootId}`

  function download(id: string) {
    sharedDownload(id)
      .then((result) => {
        startDownload(result.downloadUrl)
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  function remove() {
    if (pending) {
      return
    }
    setPending(true)
    removeShared(rootId)
      .then(async () => {
        await queryClient.invalidateQueries({
          queryKey: sharedListQuery.queryKey,
        })
        navigate("/shared")
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
      .finally(() => {
        setPending(false)
        setConfirmRemove(false)
      })
  }

  if (folder?.type === "FILE") {
    return (
      <div className="flex flex-col gap-4">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0">
            <PathNav crumbs={crumbs} base={base} />
            <h1 className="mt-1 truncate text-xl font-medium tracking-tight">
              {folder.name}
            </h1>
          </div>
          <Button
            type="button"
            variant="outline"
            onClick={() => {
              setConfirmRemove(true)
            }}
          >
            {messages.removeFromList}
          </Button>
        </div>
        <FilePreviewStage
          node={folder}
          loadPreview={sharedPreview}
          previewScope="shared"
        />
        <div>
          <Button
            type="button"
            onClick={() => {
              download(folder.id)
            }}
          >
            {messages.download}
          </Button>
        </div>
        {confirmRemove ? (
          <ConfirmDialog
            title={messages.removeFromListTitle}
            description={messages.removeFromListBody.replace(
              "{name}",
              folder.name
            )}
            confirmLabel={messages.removeFromList}
            pending={pending}
            onClose={() => {
              if (!pending) {
                setConfirmRemove(false)
              }
            }}
            onConfirm={remove}
          />
        ) : null}
      </div>
    )
  }

  const items = children.data?.items
  const files = items?.filter((item) => item.type === "FILE") ?? []
  const preview = files.find((file) => file.id === previewId) ?? null
  const pathLabel = crumbs.map((crumb) => crumb.name).join(" / ")

  function openNode(node: DriveNode) {
    if (node.type === "FOLDER") {
      navigate(
        joinPath(
          base,
          crumbs
            .slice(1)
            .map((crumb) => crumb.name)
            .concat(node.name)
        )
      )
      return
    }
    setPreviewId(node.id)
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <PathNav crumbs={crumbs} base={base} />
          <h1 className="mt-1 truncate text-xl font-medium tracking-tight">
            {folder?.name}
          </h1>
        </div>
        <Button
          type="button"
          variant="outline"
          onClick={() => {
            setConfirmRemove(true)
          }}
        >
          {messages.removeFromList}
        </Button>
      </div>
      {children.isPending ? (
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      ) : null}
      {children.isError ? (
        <p className="text-sm text-muted-foreground">
          {messages.couldNotLoadFolder}
        </p>
      ) : null}
      {items && items.length === 0 ? (
        <div className="flex flex-1 flex-col items-center justify-center gap-3 py-16 text-center">
          <FolderOpen className="size-12 text-muted-foreground" />
          <p>{messages.emptyFolder}</p>
        </div>
      ) : null}
      {items && items.length > 0 ? (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[20rem] text-sm">
            <thead className="text-left text-muted-foreground">
              <tr className="border-b">
                <th className="px-2 py-2 font-medium">{messages.nameColumn}</th>
                <th className="hidden w-28 px-2 py-2 font-medium sm:table-cell">
                  {messages.sizeColumn}
                </th>
                <th className="hidden w-44 px-2 py-2 font-medium md:table-cell">
                  {messages.modifiedColumn}
                </th>
                <th className="w-12 px-2 py-2">
                  <span className="sr-only">{messages.objectActions}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((node) => (
                <tr
                  key={node.id}
                  className="border-b"
                  onDoubleClick={() => {
                    openNode(node)
                  }}
                  onClick={() => {
                    if (coarse) {
                      openNode(node)
                    }
                  }}
                  onContextMenu={(event) => {
                    event.preventDefault()
                    setMenuId(node.id)
                  }}
                >
                  <td className="px-2 py-2">
                    <span className="flex min-w-0 items-center gap-2">
                      <NodeIcon node={node} />
                      <span className="truncate">{node.name}</span>
                    </span>
                  </td>
                  <td className="hidden px-2 py-2 text-muted-foreground sm:table-cell">
                    {node.type === "FILE" && node.sizeBytes !== null
                      ? formatBytes(node.sizeBytes, locale)
                      : "—"}
                  </td>
                  <td className="hidden px-2 py-2 text-muted-foreground md:table-cell">
                    {formatDateTime(node.updatedAt, locale)}
                  </td>
                  <td className="px-2 py-2 text-right">
                    <AccessMenu
                      open={menuId === node.id}
                      onOpenChange={(open) => {
                        setMenuId(open ? node.id : null)
                      }}
                      onOpen={() => {
                        openNode(node)
                      }}
                      onDownload={
                        node.type === "FILE"
                          ? () => {
                              download(node.id)
                            }
                          : undefined
                      }
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}
      {preview ? (
        <FilePreviewDialog
          node={preview}
          files={files}
          location={pathLabel}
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
      {confirmRemove ? (
        <ConfirmDialog
          title={messages.removeFromListTitle}
          description={messages.removeFromListBody.replace(
            "{name}",
            rootNode.name
          )}
          confirmLabel={messages.removeFromList}
          pending={pending}
          onClose={() => {
            if (!pending) {
              setConfirmRemove(false)
            }
          }}
          onConfirm={remove}
        />
      ) : null}
    </div>
  )
}
