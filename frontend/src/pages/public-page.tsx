import { useQuery, useQueryClient } from "@tanstack/react-query"
import { FolderOpen } from "lucide-react"
import { useState } from "react"
import { Link, useNavigate, useParams } from "react-router"

import { ApiError } from "@/api/client"
import type { DriveNode } from "@/api/nodes"
import {
  publicChildrenQuery,
  publicDownload,
  publicPreview,
  publicRootQuery,
} from "@/api/sharing"
import {
  FilePreviewDialog,
  FilePreviewStage,
} from "@/components/drive/file-preview-dialog"
import { NodeIcon } from "@/components/drive/node-icon"
import { LocaleMenu } from "@/components/locale-menu"
import { AccessMenu } from "@/components/share/access-menu"
import { PathNav } from "@/components/share/path-nav"
import { ThemeMenu } from "@/components/shell/theme-menu"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { driveError } from "@/lib/drive-error"
import { FolderMissing } from "@/lib/disk-path"
import { formatBytes } from "@/lib/format-bytes"
import { startDownload } from "@/lib/start-download"
import { joinPath, pathSegments, walkFolders } from "@/lib/walk-folders"
import { useLocale, useMessages } from "@/locales/use-messages"

export function PublicPage() {
  const messages = useMessages()

  return (
    <div className="flex min-h-svh flex-col">
      <header className="flex items-center justify-between p-3">
        <Link to="/" className="font-medium">
          cloud-drive
        </Link>
        <div className="flex gap-1">
          <LocaleMenu />
          <ThemeMenu />
        </div>
      </header>
      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col p-4 md:p-6">
        <PublicBody />
      </main>
      <footer className="flex flex-col items-center gap-3 border-t px-4 py-8 text-center">
        <p>{messages.storeYourFiles}</p>
        <Button asChild>
          <Link to="/register">{messages.signUp}</Link>
        </Button>
      </footer>
    </div>
  )
}

function PublicBody() {
  const messages = useMessages()
  const locale = useLocale()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const params = useParams()
  const token = params.token
  const segments = pathSegments(params["*"])
  const root = useQuery({
    ...publicRootQuery(token ?? ""),
    enabled: token !== undefined,
  })
  const rootNode = root.data
  const resolved = useQuery({
    queryKey: ["public", "resolved", token, segments],
    enabled: rootNode !== undefined && token !== undefined,
    retry: false,
    queryFn: () => {
      if (rootNode === undefined || token === undefined) {
        throw new Error("Missing public link")
      }
      return walkFolders(rootNode, segments, (id) =>
        queryClient.fetchQuery(publicChildrenQuery(token, id))
      )
    },
  })
  const folder = resolved.data?.folder
  const children = useQuery({
    ...publicChildrenQuery(token ?? "", folder?.id ?? "pending"),
    enabled: token !== undefined && folder?.type === "FOLDER",
  })
  const [menuId, setMenuId] = useState<string | null>(null)
  const [previewId, setPreviewId] = useState<string | null>(null)
  const coarse = window.matchMedia("(pointer: coarse)").matches

  if (token === undefined || isUnavailable(root.error)) {
    return <Unavailable />
  }

  if (root.isPending || (rootNode && resolved.isPending)) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (isUnavailable(resolved.error) || isUnavailable(children.error)) {
    return <Unavailable />
  }

  if (resolved.error instanceof FolderMissing && rootNode) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm">{messages.folderMissing}</p>
        <Button asChild>
          <Link to={`/s/${encodeURIComponent(token)}`}>{rootNode.name}</Link>
        </Button>
      </div>
    )
  }

  if (!rootNode || !resolved.data || root.isError || resolved.isError) {
    return (
      <p className="text-sm text-muted-foreground">{messages.requestFailed}</p>
    )
  }

  const crumbs = resolved.data.crumbs
  const base = `/s/${encodeURIComponent(token)}`

  function download(id: string) {
    publicDownload(token as string, id)
      .then((result) => {
        startDownload(result.downloadUrl)
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }

  if (folder?.type === "FILE") {
    const size =
      folder.sizeBytes === null ? "—" : formatBytes(folder.sizeBytes, locale)
    return (
      <div className="flex flex-col gap-4">
        <div>
          <h1 className="truncate text-xl font-medium tracking-tight">
            {folder.name}
          </h1>
          <p className="text-sm text-muted-foreground">{size}</p>
        </div>
        <FilePreviewStage
          node={folder}
          loadPreview={(id) => publicPreview(token, id)}
          previewScope={token}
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
      <div className="min-w-0">
        <PathNav crumbs={crumbs} base={base} />
        <h1 className="mt-1 truncate text-xl font-medium tracking-tight">
          {folder?.name}
        </h1>
      </div>
      {children.isPending ? (
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      ) : null}
      {children.isError ? (
        <p className="text-sm text-muted-foreground">
          {messages.requestFailed}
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
                <th className="w-28 px-2 py-2 font-medium">
                  {messages.sizeColumn}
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
                  <td className="px-2 py-2 text-muted-foreground">
                    {node.type === "FILE" && node.sizeBytes !== null
                      ? formatBytes(node.sizeBytes, locale)
                      : "—"}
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
      {preview && token ? (
        <FilePreviewDialog
          node={preview}
          files={files}
          location={pathLabel}
          loadPreview={(id) => publicPreview(token, id)}
          previewScope={token}
          onClose={() => {
            setPreviewId(null)
          }}
          onSelect={setPreviewId}
          onDownload={() => {
            download(preview.id)
          }}
        />
      ) : null}
    </div>
  )
}

function Unavailable() {
  const messages = useMessages()

  return (
    <div className="flex flex-1 items-center justify-center">
      <h1 className="text-xl font-medium tracking-tight">
        {messages.linkUnavailable}
      </h1>
    </div>
  )
}

function isUnavailable(error: unknown) {
  return error instanceof ApiError && error.status === 404
}
