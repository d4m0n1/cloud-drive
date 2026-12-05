import { useQuery, useQueryClient } from "@tanstack/react-query"
import { FolderOpen, LayoutGrid, LayoutList, Share2 } from "lucide-react"
import { useRef, useState } from "react"
import { Link, useNavigate } from "react-router"

import {
  childrenQuery,
  deleteNode,
  downloadNode,
  previewQuery,
  updateNode,
  type DriveNode,
} from "@/api/nodes"
import { isQuotaExceeded, quotaQuery } from "@/api/quota"
import {
  filesFromDrop,
  useDriveCommands,
  useUploadNotice,
} from "@/components/drive/drive-commands"
import { FilePreviewDialog } from "@/components/drive/file-preview-dialog"
import {
  invalidateMovedFolders,
  MoveDialog,
} from "@/components/drive/move-dialog"
import { NameDialog } from "@/components/drive/name-dialog"
import { NodeIcon } from "@/components/drive/node-icon"
import { NodeMenu } from "@/components/drive/node-menu"
import { ShareDialog } from "@/components/share/share-dialog"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { driveError } from "@/lib/drive-error"
import { diskPath } from "@/lib/disk-path"
import { formatDateTime } from "@/lib/format-date"
import { formatBytes } from "@/lib/format-bytes"
import { previewKind } from "@/lib/preview-kind"
import { cn } from "@/lib/utils"
import { useLocale, useMessages } from "@/locales/use-messages"

const VIEW_KEY = "drive-view"

export function FolderView({
  crumbs,
  items,
  pending,
  failed,
}: {
  crumbs: DriveNode[]
  items: DriveNode[] | undefined
  pending: boolean
  failed: boolean
}) {
  const messages = useMessages()
  const locale = useLocale()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const quota = useQuery(quotaQuery)
  const commands = useDriveCommands()
  const notice = useUploadNotice()
  const [view, setView] = useState<"table" | "grid">(readView)
  const [menuId, setMenuId] = useState<string | null>(null)
  const [previewId, setPreviewId] = useState<string | null>(null)
  const [shareNode, setShareNode] = useState<DriveNode | null>(null)
  const [renameNode, setRenameNode] = useState<DriveNode | null>(null)
  const [renameError, setRenameError] = useState<string | null>(null)
  const [renaming, setRenaming] = useState(false)
  const [moveNode, setMoveNode] = useState<DriveNode | null>(null)
  const [dragging, setDragging] = useState(false)
  const dragDepth = useRef(0)
  const folder = crumbs[crumbs.length - 1]
  const segments = crumbs.slice(1).map((crumb) => crumb.name)
  const files = items?.filter((item) => item.type === "FILE") ?? []
  const preview = files.find((file) => file.id === previewId) ?? null
  const location = crumbs
    .map((crumb, index) => (index === 0 ? messages.myDrive : crumb.name))
    .join(" / ")
  const blocked = quota.data ? isQuotaExceeded(quota.data) : false
  const coarse = window.matchMedia("(pointer: coarse)").matches

  function remember(next: "table" | "grid") {
    localStorage.setItem(VIEW_KEY, next)
    setView(next)
  }

  function openNode(node: DriveNode) {
    if (node.type === "FOLDER") {
      navigate(diskPath([...segments, node.name]))
      return
    }
    setPreviewId(node.id)
  }

  function download(node: DriveNode) {
    downloadNode(node.id)
      .then((result) => {
        const anchor = document.createElement("a")
        anchor.href = result.downloadUrl
        anchor.rel = "noopener"
        document.body.append(anchor)
        anchor.click()
        anchor.remove()
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  function remove(node: DriveNode) {
    deleteNode(node.id)
      .then(async () => {
        await queryClient.invalidateQueries({
          queryKey: childrenQuery(folder.id).queryKey,
        })
        setPreviewId((current) => (current === node.id ? null : current))
        setShareNode((current) => (current?.id === node.id ? null : current))
        toast({ title: messages.movedToTrash, variant: "success" })
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  function uploadDropped(data: DataTransfer) {
    if (blocked) {
      toast({ title: messages.quotaExceeded, variant: "error" })
      return
    }
    const dropped = filesFromDrop(data)
    notice(dropped.skippedDirectory, dropped.files.length)
    if (dropped.files.length > 0) {
      commands.uploadFiles(dropped.files, folder.id)
    }
  }

  const actions = {
    onOpen: openNode,
    onDownload: download,
    onRename: (node: DriveNode) => {
      setRenameError(null)
      setRenameNode(node)
    },
    onMove: setMoveNode,
    onShare: setShareNode,
    onDelete: remove,
  }

  return (
    <div
      className={cn(
        "flex min-h-[60vh] flex-col gap-4 rounded-lg",
        dragging && "ring-2 ring-primary"
      )}
      onDragEnter={(event) => {
        if (!hasFiles(event.dataTransfer)) {
          return
        }
        event.preventDefault()
        dragDepth.current += 1
        setDragging(true)
      }}
      onDragOver={(event) => {
        if (hasFiles(event.dataTransfer)) {
          event.preventDefault()
        }
      }}
      onDragLeave={() => {
        dragDepth.current = Math.max(0, dragDepth.current - 1)
        if (dragDepth.current === 0) {
          setDragging(false)
        }
      }}
      onDrop={(event) => {
        if (!hasFiles(event.dataTransfer)) {
          return
        }
        event.preventDefault()
        dragDepth.current = 0
        setDragging(false)
        uploadDropped(event.dataTransfer)
      }}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <nav aria-label={messages.breadcrumbs}>
            <ol className="flex flex-wrap items-center gap-1 text-sm text-muted-foreground">
              {crumbs.map((crumb, index) => {
                const last = index === crumbs.length - 1
                const label = index === 0 ? messages.myDrive : crumb.name
                const path = diskPath(
                  crumbs.slice(1, index + 1).map((item) => item.name)
                )
                return (
                  <li key={crumb.id} className="flex items-center gap-1">
                    {index > 0 ? <span aria-hidden="true">/</span> : null}
                    {last ? (
                      <span className="text-foreground">{label}</span>
                    ) : (
                      <Link
                        className="underline-offset-4 hover:underline"
                        to={path}
                      >
                        {label}
                      </Link>
                    )}
                  </li>
                )
              })}
            </ol>
          </nav>
          <h1 className="mt-1 truncate text-xl font-medium tracking-tight">
            {segments.length === 0 ? messages.myDrive : folder.name}
          </h1>
        </div>
        <div className="flex shrink-0 gap-1">
          <Button
            type="button"
            size="icon"
            variant={view === "table" ? "secondary" : "ghost"}
            aria-pressed={view === "table"}
            aria-label={messages.tableView}
            onClick={() => {
              remember("table")
            }}
          >
            <LayoutList />
          </Button>
          <Button
            type="button"
            size="icon"
            variant={view === "grid" ? "secondary" : "ghost"}
            aria-pressed={view === "grid"}
            aria-label={messages.gridView}
            onClick={() => {
              remember("grid")
            }}
          >
            <LayoutGrid />
          </Button>
        </div>
      </div>
      {dragging ? (
        <p className="text-sm text-muted-foreground">{messages.dropFiles}</p>
      ) : null}
      {pending ? (
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      ) : failed || !items ? (
        <p className="text-sm text-muted-foreground">
          {messages.couldNotLoadFolder}
        </p>
      ) : items.length === 0 ? (
        <div className="flex flex-1 flex-col items-center justify-center gap-3 py-16 text-center">
          <FolderOpen className="size-12 text-muted-foreground" />
          <p>{messages.emptyFolder}</p>
          <div className="flex flex-wrap justify-center gap-2">
            <Button
              type="button"
              disabled={blocked}
              onClick={commands.requestUpload}
            >
              {messages.uploadFile}
            </Button>
            <Button
              type="button"
              variant="outline"
              disabled={blocked}
              onClick={commands.requestCreateFolder}
            >
              {messages.createFolder}
            </Button>
          </div>
        </div>
      ) : view === "table" ? (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[36rem] text-sm">
            <thead className="text-left text-muted-foreground">
              <tr className="border-b">
                <th className="px-2 py-2 font-medium">{messages.nameColumn}</th>
                <th className="w-28 px-2 py-2 font-medium">
                  {messages.sizeColumn}
                </th>
                <th className="w-44 px-2 py-2 font-medium">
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
                  className="border-b last:border-b-0"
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
                      {node.shared ? (
                        <Share2
                          className="size-3.5 shrink-0 text-muted-foreground"
                          aria-label={messages.sharedObject}
                        />
                      ) : null}
                    </span>
                  </td>
                  <td className="px-2 py-2 text-muted-foreground">
                    {node.type === "FILE" && node.sizeBytes !== null
                      ? formatBytes(node.sizeBytes, locale)
                      : "—"}
                  </td>
                  <td className="px-2 py-2 text-muted-foreground">
                    {formatDateTime(node.updatedAt, locale)}
                  </td>
                  <td className="px-2 py-2 text-right">
                    <NodeMenu
                      node={node}
                      open={menuId === node.id}
                      onOpenChange={(open) => {
                        setMenuId(open ? node.id : null)
                      }}
                      onOpen={() => {
                        openNode(node)
                      }}
                      onDownload={() => {
                        download(node)
                      }}
                      onRename={() => {
                        actions.onRename(node)
                      }}
                      onMove={() => {
                        actions.onMove(node)
                      }}
                      onShare={() => {
                        actions.onShare(node)
                      }}
                      onDelete={() => {
                        actions.onDelete(node)
                      }}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
          {items.map((node) => (
            <li
              key={node.id}
              className="relative flex flex-col items-center gap-2 rounded-lg border p-3 text-center"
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
              <span className="absolute top-1 right-1">
                <NodeMenu
                  node={node}
                  open={menuId === node.id}
                  onOpenChange={(open) => {
                    setMenuId(open ? node.id : null)
                  }}
                  onOpen={() => {
                    openNode(node)
                  }}
                  onDownload={() => {
                    download(node)
                  }}
                  onRename={() => {
                    actions.onRename(node)
                  }}
                  onMove={() => {
                    actions.onMove(node)
                  }}
                  onShare={() => {
                    actions.onShare(node)
                  }}
                  onDelete={() => {
                    actions.onDelete(node)
                  }}
                />
              </span>
              <GridPreview node={node} />
              <span className="flex w-full items-center justify-center gap-1">
                <span className="truncate text-sm">{node.name}</span>
                {node.shared ? (
                  <Share2
                    className="size-3.5 shrink-0 text-muted-foreground"
                    aria-label={messages.sharedObject}
                  />
                ) : null}
              </span>
            </li>
          ))}
        </ul>
      )}
      {preview ? (
        <FilePreviewDialog
          node={preview}
          files={files}
          location={location}
          onClose={() => {
            if (shareNode !== null) {
              return
            }
            setPreviewId(null)
          }}
          onSelect={setPreviewId}
          onDownload={() => {
            download(preview)
          }}
          onShare={() => {
            setShareNode(preview)
          }}
          onDelete={() => {
            remove(preview)
          }}
        />
      ) : null}
      {renameNode ? (
        <NameDialog
          title={messages.rename}
          initialName={renameNode.name}
          nodeType={renameNode.type}
          pending={renaming}
          serverError={renameError}
          onClose={() => {
            if (!renaming) {
              setRenameNode(null)
            }
          }}
          onSubmit={(name) => {
            const node = renameNode
            setRenaming(true)
            setRenameError(null)
            updateNode(node.id, { name })
              .then(async () => {
                await queryClient.invalidateQueries({
                  queryKey: childrenQuery(folder.id).queryKey,
                })
                setRenameNode(null)
              })
              .catch((error: unknown) => {
                setRenameError(driveError(error, messages))
              })
              .finally(() => {
                setRenaming(false)
              })
          }}
        />
      ) : null}
      {shareNode ? (
        <ShareDialog
          key={shareNode.id}
          node={shareNode}
          onClose={() => {
            setShareNode(null)
          }}
          onChanged={() => {
            void queryClient.invalidateQueries({
              queryKey: childrenQuery(folder.id).queryKey,
            })
          }}
        />
      ) : null}
      {moveNode ? (
        <MoveDialog
          node={moveNode}
          onClose={() => {
            setMoveNode(null)
          }}
          onMoved={(fromParentId, toParentId) => {
            invalidateMovedFolders(queryClient, fromParentId, toParentId)
          }}
        />
      ) : null}
    </div>
  )
}

function GridPreview({ node }: { node: DriveNode }) {
  const image = previewKind(node) === "image"
  const preview = useQuery({
    ...previewQuery(node.id),
    enabled: image,
  })

  if (preview.data) {
    return (
      <img
        src={preview.data.previewUrl}
        alt=""
        className="size-16 rounded-md object-cover"
      />
    )
  }

  return <NodeIcon node={node} className="size-10" />
}

function readView(): "table" | "grid" {
  return localStorage.getItem(VIEW_KEY) === "grid" ? "grid" : "table"
}

function hasFiles(data: DataTransfer) {
  return [...data.types].includes("Files")
}
