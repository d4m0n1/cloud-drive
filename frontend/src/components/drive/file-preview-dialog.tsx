import { useQuery } from "@tanstack/react-query"
import { ChevronLeft, ChevronRight } from "lucide-react"
import { useEffect, useState, type ReactNode } from "react"

import { ApiError } from "@/api/client"
import { previewNode, previewQuery, type DriveNode } from "@/api/nodes"
import { NodeIcon } from "@/components/drive/node-icon"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { formatDateTime } from "@/lib/format-date"
import { formatBytes } from "@/lib/format-bytes"
import { fileFormat, previewKind, type PreviewKind } from "@/lib/preview-kind"
import { useLocale, useMessages } from "@/locales/use-messages"

export function FilePreviewDialog({
  node,
  files,
  location,
  onClose,
  onSelect,
  onDownload,
  onDelete,
  onShare,
  loadPreview = previewNode,
  previewScope = "owner",
}: {
  node: DriveNode
  files: DriveNode[]
  location: string
  onClose: () => void
  onSelect: (id: string) => void
  onDownload: () => void
  onDelete?: () => void
  onShare?: () => void
  loadPreview?: (id: string) => Promise<{ previewUrl: string }>
  previewScope?: string
}) {
  const messages = useMessages()
  const locale = useLocale()
  const index = files.findIndex((file) => file.id === node.id)
  const previous = index > 0 ? files[index - 1] : null
  const next = index >= 0 && index < files.length - 1 ? files[index + 1] : null
  const format = fileFormat(node.name, node.contentType) ?? "—"
  const size =
    node.sizeBytes === null ? "—" : formatBytes(node.sizeBytes, locale)

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.altKey || event.ctrlKey || event.metaKey || isTyping(event)) {
        return
      }
      if (event.key === "ArrowLeft" && previous) {
        event.preventDefault()
        onSelect(previous.id)
      }
      if (event.key === "ArrowRight" && next) {
        event.preventDefault()
        onSelect(next.id)
      }
    }

    window.addEventListener("keydown", onKeyDown)
    return () => {
      window.removeEventListener("keydown", onKeyDown)
    }
  }, [next, onSelect, previous])

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) {
          onClose()
        }
      }}
    >
      <DialogContent
        aria-describedby={undefined}
        className="flex max-h-[calc(100dvh-2rem)] max-w-3xl flex-col overflow-y-auto"
        onInteractOutside={keepPreviewOpen}
        onPointerDownOutside={keepPreviewOpen}
        onFocusOutside={keepPreviewOpen}
      >
        <DialogHeader className="min-w-0">
          <DialogTitle className="truncate">{node.name}</DialogTitle>
        </DialogHeader>
        <FilePreviewStage
          node={node}
          loadPreview={loadPreview}
          previewScope={previewScope}
        />
        <dl className="grid grid-cols-[max-content_minmax(0,1fr)] gap-x-4 gap-y-1">
          <dt className="text-muted-foreground">{messages.sizeColumn}</dt>
          <dd>{size}</dd>
          <dt className="text-muted-foreground">{messages.typeColumn}</dt>
          <dd>{format}</dd>
          <dt className="text-muted-foreground">{messages.uploaded}</dt>
          <dd>{formatDateTime(node.createdAt, locale)}</dd>
          <dt className="text-muted-foreground">{messages.modifiedColumn}</dt>
          <dd>{formatDateTime(node.updatedAt, locale)}</dd>
          <dt className="text-muted-foreground">{messages.location}</dt>
          <dd className="break-all">{location}</dd>
        </dl>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex gap-1">
            <Button
              type="button"
              size="icon"
              variant="outline"
              aria-label={messages.previousFile}
              disabled={previous === null}
              onClick={() => {
                if (previous) {
                  onSelect(previous.id)
                }
              }}
            >
              <ChevronLeft />
            </Button>
            <Button
              type="button"
              size="icon"
              variant="outline"
              aria-label={messages.nextFile}
              disabled={next === null}
              onClick={() => {
                if (next) {
                  onSelect(next.id)
                }
              }}
            >
              <ChevronRight />
            </Button>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button type="button" onClick={onDownload}>
              {messages.download}
            </Button>
            {onShare ? (
              <Button type="button" variant="outline" onClick={onShare}>
                {messages.share}
              </Button>
            ) : null}
            {onDelete ? (
              <Button type="button" variant="destructive" onClick={onDelete}>
                {messages.delete}
              </Button>
            ) : null}
            <DialogClose asChild>
              <Button type="button" variant="outline">
                {messages.close}
              </Button>
            </DialogClose>
          </div>
        </div>
      </DialogContent>
    </Dialog>
  )
}

export function FilePreviewStage({
  node,
  loadPreview = previewNode,
  previewScope = "owner",
}: {
  node: DriveNode
  loadPreview?: (id: string) => Promise<{ previewUrl: string }>
  previewScope?: string
}) {
  const kind = previewKind(node)

  return (
    <div className="relative h-[min(24rem,45dvh)] overflow-hidden rounded-lg bg-muted">
      {kind === null ? (
        <Centered>
          <NodeIcon node={node} className="size-16" />
        </Centered>
      ) : (
        <PreviewBody
          key={node.id}
          node={node}
          kind={kind}
          loadPreview={loadPreview}
          previewScope={previewScope}
        />
      )}
    </div>
  )
}

function PreviewBody({
  node,
  kind,
  loadPreview,
  previewScope,
}: {
  node: DriveNode
  kind: PreviewKind
  loadPreview: (id: string) => Promise<{ previewUrl: string }>
  previewScope: string
}) {
  const messages = useMessages()
  const [broken, setBroken] = useState(false)
  const preview = useQuery(
    previewScope === "owner"
      ? previewQuery(node.id)
      : {
          queryKey: ["preview", previewScope, node.id],
          queryFn: () => loadPreview(node.id),
          retry: false,
          staleTime: 60_000,
        }
  )
  const url = preview.data?.previewUrl
  const refused =
    preview.error instanceof ApiError && preview.error.status === 400

  if (preview.isPending) {
    return (
      <Centered>
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      </Centered>
    )
  }

  if (refused || broken) {
    return (
      <Centered>
        <NodeIcon node={node} className="size-16" />
      </Centered>
    )
  }

  if (url === undefined || !isHttpUrl(url)) {
    return (
      <Centered>
        <p className="text-sm text-muted-foreground">
          {messages.couldNotPreview}
        </p>
      </Centered>
    )
  }

  if (kind === "image") {
    return (
      <Centered>
        <img
          src={url}
          alt=""
          className="max-h-full max-w-full object-contain"
          referrerPolicy="no-referrer"
          onError={() => {
            setBroken(true)
          }}
        />
      </Centered>
    )
  }

  // Storage URLs are cross-origin and send no CORS header, so the page cannot
  // read the bytes. A frame can still display text/plain and PDF.
  return (
    <iframe
      title={node.name}
      src={url}
      referrerPolicy="no-referrer"
      sandbox={kind === "text" ? "" : undefined}
      className="size-full border-0 bg-white"
    />
  )
}

function Centered({ children }: { children: ReactNode }) {
  return (
    <div className="flex size-full items-center justify-center">{children}</div>
  )
}

function keepPreviewOpen(event: {
  target: EventTarget | null
  preventDefault: () => void
}) {
  const target = event.target
  if (target instanceof Element && target.tagName === "IFRAME") {
    event.preventDefault()
  }
}

function isHttpUrl(value: string) {
  return value.startsWith("https://") || value.startsWith("http://")
}

function isTyping(event: KeyboardEvent) {
  const target = event.target
  return (
    target instanceof HTMLInputElement ||
    target instanceof HTMLTextAreaElement ||
    (target instanceof HTMLElement && target.isContentEditable)
  )
}
