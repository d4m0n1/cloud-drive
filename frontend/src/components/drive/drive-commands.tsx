import { useQueryClient } from "@tanstack/react-query"
import { X } from "lucide-react"
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react"
import { useLocation } from "react-router"

import { ApiError } from "@/api/client"
import {
  abortUpload,
  completeUpload,
  createFolder,
  initiateUpload,
  rootQuery,
} from "@/api/nodes"
import { putToPresignedUrl } from "@/api/upload-transfer"
import { NameDialog } from "@/components/drive/name-dialog"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { detailMessage, driveError } from "@/lib/drive-error"
import { isDrivePath } from "@/lib/disk-path"
import { MAX_FILE_BYTES, nameProblem } from "@/lib/node-names"
import { useMessages } from "@/locales/use-messages"

const CONCURRENT_UPLOADS = 3

type UploadStatus = "queued" | "uploading" | "done" | "error"

type UploadItem = {
  localId: string
  name: string
  parentId: string
  file: File
  progress: number
  status: UploadStatus
  errorDetail?: string
  uploadId?: string
  abort?: () => void
}

type DriveCommands = {
  folderId: string | null
  setFolderId: (folderId: string | null) => void
  requestUpload: () => void
  requestCreateFolder: () => void
  uploadFiles: (files: File[], parentId: string) => void
}

const DriveCommandsContext = createContext<DriveCommands | undefined>(undefined)

export function DriveCommandsProvider({ children }: { children: ReactNode }) {
  const messages = useMessages()
  const { toast } = useToast()
  const location = useLocation()
  const queryClient = useQueryClient()
  const input = useRef<HTMLInputElement>(null)
  const folderIdRef = useRef<string | null>(null)
  const locationRef = useRef(location)
  const itemsRef = useRef<UploadItem[]>([])
  const running = useRef(0)
  const [folderId, setFolderIdState] = useState<string | null>(null)
  const [items, setItems] = useState<UploadItem[]>([])
  const [createParentId, setCreateParentId] = useState<string | null>(null)
  const [creating, setCreating] = useState(false)
  const [createError, setCreateError] = useState<string | null>(null)

  useEffect(() => {
    locationRef.current = location
  }, [location])

  const sync = useCallback((next: UploadItem[]) => {
    itemsRef.current = next
    setItems(next)
  }, [])

  const patch = useCallback(
    (localId: string, partial: Partial<UploadItem>) => {
      if (!itemsRef.current.some((item) => item.localId === localId)) {
        return
      }
      sync(
        itemsRef.current.map((item) =>
          item.localId === localId ? { ...item, ...partial } : item
        )
      )
    },
    [sync]
  )

  const still = useCallback((localId: string) => {
    return itemsRef.current.some((item) => item.localId === localId)
  }, [])

  const run = useCallback(
    async (item: UploadItem) => {
      let uploadId: string | undefined
      try {
        const contentType = item.file.type || "application/octet-stream"
        const initiated = await initiateUpload({
          parentId: item.parentId,
          name: item.name,
          sizeBytes: item.file.size,
          contentType,
        })
        uploadId = initiated.uploadId
        if (!still(item.localId)) {
          await abortUpload(uploadId).catch(() => undefined)
          return
        }
        patch(item.localId, { uploadId })
        const transfer = putToPresignedUrl(
          initiated.uploadUrl,
          item.file,
          contentType,
          (ratio) => {
            patch(item.localId, { progress: ratio })
          }
        )
        patch(item.localId, { abort: transfer.abort })
        await transfer.promise
        if (!still(item.localId)) {
          await abortUpload(uploadId).catch(() => undefined)
          return
        }
        await completeUpload(uploadId)
        patch(item.localId, { status: "done", progress: 1, abort: undefined })
        await queryClient.invalidateQueries({
          queryKey: ["nodes", item.parentId, "children"],
        })
        await queryClient.invalidateQueries({ queryKey: ["quota"] })
      } catch (error) {
        if (error instanceof DOMException && error.name === "AbortError") {
          return
        }
        if (uploadId) {
          await abortUpload(uploadId).catch(() => undefined)
        }
        patch(item.localId, {
          status: "error",
          abort: undefined,
          errorDetail:
            error instanceof ApiError ? error.problem.detail : undefined,
        })
      }
    },
    [patch, queryClient, still]
  )

  const pumpRef = useRef<() => void>(() => undefined)

  useEffect(() => {
    pumpRef.current = () => {
      while (running.current < CONCURRENT_UPLOADS) {
        const next = itemsRef.current.find((item) => item.status === "queued")
        if (!next) {
          return
        }
        running.current += 1
        patch(next.localId, { status: "uploading", progress: 0 })
        void run(next).finally(() => {
          running.current -= 1
          pumpRef.current()
        })
      }
    }
  }, [patch, run])

  const uploadFiles = useCallback(
    (files: File[], parentId: string) => {
      const next = files.map((file) => {
        const problem = nameProblem(file.name)
        const base = {
          localId: crypto.randomUUID(),
          name: file.name,
          parentId,
          file,
          progress: 0,
        }
        if (problem !== null) {
          return {
            ...base,
            status: "error" as const,
            errorDetail: "Invalid name",
          }
        }
        if (file.size > MAX_FILE_BYTES) {
          return {
            ...base,
            status: "error" as const,
            errorDetail: "File is too large",
          }
        }
        return { ...base, status: "queued" as const }
      })
      sync([...itemsRef.current, ...next])
      pumpRef.current()
    },
    [sync]
  )

  const resolveTarget = useCallback(async () => {
    const pathname = locationRef.current.pathname
    if (isDrivePath(pathname)) {
      return folderIdRef.current
    }
    const root = await queryClient.fetchQuery(rootQuery)
    return root.id
  }, [queryClient])

  const setFolderId = useCallback((next: string | null) => {
    folderIdRef.current = next
    setFolderIdState(next)
  }, [])

  const requestUpload = useCallback(() => {
    input.current?.click()
  }, [])

  const requestCreateFolder = useCallback(() => {
    void resolveTarget()
      .then((parentId) => {
        if (!parentId) {
          return
        }
        setCreateError(null)
        setCreateParentId(parentId)
      })
      .catch((error: unknown) => {
        toast({ title: driveError(error, messages), variant: "error" })
      })
  }, [messages, resolveTarget, toast])

  const cancel = useCallback(
    (localId: string) => {
      const item = itemsRef.current.find((entry) => entry.localId === localId)
      if (!item || item.status === "done" || item.status === "error") {
        return
      }
      item.abort?.()
      if (item.uploadId) {
        void abortUpload(item.uploadId).catch(() => undefined)
      }
      sync(itemsRef.current.filter((entry) => entry.localId !== localId))
    },
    [sync]
  )

  const value = useMemo(
    () => ({
      folderId,
      setFolderId,
      requestUpload,
      requestCreateFolder,
      uploadFiles,
    }),
    [folderId, requestCreateFolder, requestUpload, setFolderId, uploadFiles]
  )

  const doneCount = items.filter((item) => item.status === "done").length
  const busy = items.some(
    (item) => item.status === "queued" || item.status === "uploading"
  )

  return (
    <DriveCommandsContext.Provider value={value}>
      {children}
      <input
        ref={input}
        type="file"
        multiple
        className="hidden"
        onChange={(event) => {
          const files = [...(event.target.files ?? [])]
          event.target.value = ""
          if (files.length === 0) {
            return
          }
          void resolveTarget()
            .then((parentId) => {
              if (!parentId) {
                return
              }
              uploadFiles(files, parentId)
            })
            .catch((error: unknown) => {
              toast({ title: driveError(error, messages), variant: "error" })
            })
        }}
      />
      {items.length > 0 ? (
        <section className="fixed right-4 bottom-4 z-50 flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2 rounded-lg border bg-popover p-3 text-popover-foreground shadow-lg">
          <div className="flex items-center justify-between gap-2">
            <p className="text-sm font-medium">
              {messages.uploadedOf
                .replace("{done}", String(doneCount))
                .replace("{total}", String(items.length))}
            </p>
            {busy ? null : (
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={messages.close}
                onClick={() => {
                  sync([])
                }}
              >
                <X />
              </Button>
            )}
          </div>
          <ul className="flex max-h-64 flex-col gap-2 overflow-y-auto">
            {items.map((item) => (
              <li key={item.localId} className="flex flex-col gap-1">
                <div className="flex items-center gap-2">
                  <p className="min-w-0 flex-1 truncate text-sm">{item.name}</p>
                  {item.status === "queued" || item.status === "uploading" ? (
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={messages.cancelUpload}
                      onClick={() => {
                        cancel(item.localId)
                      }}
                    >
                      <X />
                    </Button>
                  ) : null}
                </div>
                {item.status === "uploading" || item.status === "queued" ? (
                  <div
                    className="h-1 overflow-hidden rounded-full bg-muted"
                    role="progressbar"
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-valuenow={Math.round(item.progress * 100)}
                    aria-label={item.name}
                  >
                    <div
                      className="h-full bg-primary"
                      style={{ width: `${item.progress * 100}%` }}
                    />
                  </div>
                ) : null}
                {item.status === "error" ? (
                  <p className="text-xs text-destructive">
                    {detailMessage(item.errorDetail, messages)}
                  </p>
                ) : null}
              </li>
            ))}
          </ul>
        </section>
      ) : null}
      {createParentId ? (
        <NameDialog
          title={messages.createFolder}
          initialName=""
          nodeType="FOLDER"
          pending={creating}
          serverError={createError}
          onClose={() => {
            if (!creating) {
              setCreateParentId(null)
            }
          }}
          onSubmit={(name) => {
            const parentId = createParentId
            setCreating(true)
            setCreateError(null)
            createFolder(parentId, name)
              .then(async () => {
                await queryClient.invalidateQueries({
                  queryKey: ["nodes", parentId, "children"],
                })
                setCreateParentId(null)
              })
              .catch((error: unknown) => {
                setCreateError(driveError(error, messages))
              })
              .finally(() => {
                setCreating(false)
              })
          }}
        />
      ) : null}
    </DriveCommandsContext.Provider>
  )
}

export function useDriveCommands() {
  const context = useContext(DriveCommandsContext)
  if (context === undefined) {
    throw new Error(
      "useDriveCommands must be used within a DriveCommandsProvider"
    )
  }
  return context
}

export function filesFromDrop(data: DataTransfer) {
  const files: File[] = []
  let skippedDirectory = false
  const entries = [...data.items]
  if (entries.length === 0) {
    return { files: [...data.files], skippedDirectory }
  }

  for (const item of entries) {
    if (item.kind !== "file") {
      continue
    }
    const entry = (
      item as DataTransferItem & {
        webkitGetAsEntry?: () => { isDirectory: boolean } | null
      }
    ).webkitGetAsEntry?.()
    if (entry?.isDirectory) {
      skippedDirectory = true
      continue
    }
    const file = item.getAsFile()
    if (file) {
      files.push(file)
    }
  }

  return { files, skippedDirectory }
}

export function useUploadNotice() {
  const { toast } = useToast()
  const messages = useMessages()
  return (skippedDirectory: boolean, fileCount: number) => {
    if (skippedDirectory && fileCount === 0) {
      toast({ title: messages.filesOnly, variant: "error" })
    }
  }
}
