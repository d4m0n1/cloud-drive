import {
  useQuery,
  useQueryClient,
  type QueryClient,
} from "@tanstack/react-query"
import { useEffect } from "react"
import { Link, Navigate, useLocation } from "react-router"

import { ApiError } from "@/api/client"
import { childrenQuery, rootQuery, type DriveNode } from "@/api/nodes"
import { FolderView } from "@/components/drive/folder-view"
import { useDriveCommands } from "@/components/drive/drive-commands"
import { Button } from "@/components/ui/button"
import { diskSegments, FolderMissing } from "@/lib/disk-path"
import { useMessages } from "@/locales/use-messages"

export function DrivePage() {
  const messages = useMessages()
  const location = useLocation()
  const queryClient = useQueryClient()
  const { setFolderId } = useDriveCommands()
  const segments = diskSegments(location.pathname)
  const root = useQuery(rootQuery)
  const resolved = useQuery({
    queryKey: ["nodes", "resolved", root.data?.id ?? null, segments],
    enabled: root.data !== undefined,
    queryFn: () =>
      resolveFolder(
        queryClient.getQueryData(rootQuery.queryKey),
        segments,
        queryClient
      ),
  })
  const folderId = resolved.data?.folder.id
  const children = useQuery({
    ...childrenQuery(folderId ?? "pending"),
    enabled: folderId !== undefined,
  })

  useEffect(() => {
    setFolderId(folderId ?? null)
    return () => {
      setFolderId(null)
    }
  }, [folderId, setFolderId])

  const failure =
    root.error ??
    (resolved.error instanceof FolderMissing ? null : resolved.error)
  if (failure instanceof ApiError && failure.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  if (root.isPending || (root.data && resolved.isPending)) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (resolved.error instanceof FolderMissing) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm">{messages.folderMissing}</p>
        <Button asChild>
          <Link to="/disk">{messages.myDrive}</Link>
        </Button>
      </div>
    )
  }

  if (!resolved.data || failure) {
    return (
      <p className="text-sm text-muted-foreground">
        {messages.couldNotLoadFolder}
      </p>
    )
  }

  if (children.error instanceof ApiError && children.error.status === 401) {
    const next = `${location.pathname}${location.search}`
    return <Navigate to={`/login?next=${encodeURIComponent(next)}`} replace />
  }

  return (
    <FolderView
      crumbs={resolved.data.crumbs}
      items={children.data?.items}
      pending={children.isPending}
      failed={children.isError}
    />
  )
}

async function resolveFolder(
  root: DriveNode | undefined,
  segments: string[],
  queryClient: QueryClient
) {
  if (!root) {
    throw new Error("Missing root")
  }

  let current = root
  const crumbs = [current]
  for (const segment of segments) {
    const list = await queryClient.fetchQuery(childrenQuery(current.id))
    const next = list.items.find(
      (item) => item.type === "FOLDER" && item.name === segment
    )
    if (!next) {
      throw new FolderMissing()
    }
    current = next
    crumbs.push(next)
  }

  return { folder: current, crumbs }
}
