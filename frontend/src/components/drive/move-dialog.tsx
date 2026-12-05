import { useQuery, type QueryClient } from "@tanstack/react-query"
import { ChevronRight } from "lucide-react"
import { useState } from "react"

import {
  childrenQuery,
  rootQuery,
  updateNode,
  type DriveNode,
} from "@/api/nodes"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { driveError } from "@/lib/drive-error"
import { cn } from "@/lib/utils"
import { useMessages } from "@/locales/use-messages"

export function MoveDialog({
  node,
  onClose,
  onMoved,
}: {
  node: DriveNode
  onClose: () => void
  onMoved: (fromParentId: string | null, toParentId: string) => void
}) {
  const messages = useMessages()
  const { toast } = useToast()
  const root = useQuery(rootQuery)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const blocked = new Set<string>()
  if (node.parentId) {
    blocked.add(node.parentId)
  }
  if (node.type === "FOLDER") {
    blocked.add(node.id)
  }
  const destinationBlocked = selectedId === null || blocked.has(selectedId)

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) {
          onClose()
        }
      }}
    >
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{messages.move}</DialogTitle>
        </DialogHeader>
        <div className="max-h-80 overflow-y-auto rounded-lg border p-2">
          {root.data ? (
            <FolderBranch
              folder={root.data}
              label={messages.myDrive}
              depth={0}
              movedId={node.type === "FOLDER" ? node.id : null}
              blocked={blocked}
              selectedId={selectedId}
              onSelect={setSelectedId}
            />
          ) : (
            <p className="px-2 py-1 text-sm text-muted-foreground">
              {root.isError ? messages.couldNotLoadFolder : messages.loading}
            </p>
          )}
        </div>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={onClose}>
            {messages.cancel}
          </Button>
          <Button
            type="button"
            disabled={destinationBlocked || pending}
            onClick={() => {
              if (selectedId === null) {
                return
              }
              setPending(true)
              updateNode(node.id, { parentId: selectedId })
                .then(() => {
                  onMoved(node.parentId, selectedId)
                  onClose()
                })
                .catch((error: unknown) => {
                  toast({
                    title: driveError(error, messages),
                    variant: "error",
                  })
                  setPending(false)
                })
            }}
          >
            {messages.move}
          </Button>
        </div>
      </DialogContent>
    </Dialog>
  )
}

function FolderBranch({
  folder,
  label,
  depth,
  movedId,
  blocked,
  selectedId,
  onSelect,
}: {
  folder: DriveNode
  label: string
  depth: number
  movedId: string | null
  blocked: Set<string>
  selectedId: string | null
  onSelect: (id: string) => void
}) {
  const messages = useMessages()
  const [open, setOpen] = useState(depth === 0)
  const isMoved = folder.id === movedId
  const cannotSelect = blocked.has(folder.id)
  const children = useQuery({
    ...childrenQuery(folder.id),
    enabled: open && !isMoved,
  })
  const folders =
    children.data?.items.filter((item) => item.type === "FOLDER") ?? []

  return (
    <div>
      <div
        className="flex items-center gap-1"
        style={{ paddingLeft: depth * 16 }}
      >
        {isMoved ? (
          <span className="size-6 shrink-0" />
        ) : (
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-expanded={open}
            aria-label={label}
            onClick={() => {
              setOpen((current) => !current)
            }}
          >
            <ChevronRight className={cn(open && "rotate-90")} />
          </Button>
        )}
        <button
          type="button"
          disabled={cannotSelect}
          className={cn(
            "min-w-0 flex-1 truncate rounded-md px-2 py-1 text-left text-sm",
            selectedId === folder.id && "bg-accent text-accent-foreground",
            cannotSelect && "cursor-not-allowed opacity-50"
          )}
          onClick={() => {
            if (!cannotSelect) {
              onSelect(folder.id)
            }
          }}
        >
          {label}
        </button>
      </div>
      {open && !isMoved ? (
        children.isPending ? (
          <p
            className="py-1 text-sm text-muted-foreground"
            style={{ paddingLeft: (depth + 1) * 16 + 28 }}
          >
            {messages.loading}
          </p>
        ) : (
          folders.map((child) => (
            <FolderBranch
              key={child.id}
              folder={child}
              label={child.name}
              depth={depth + 1}
              movedId={movedId}
              blocked={blocked}
              selectedId={selectedId}
              onSelect={onSelect}
            />
          ))
        )
      ) : null}
    </div>
  )
}

export function invalidateMovedFolders(
  queryClient: QueryClient,
  fromParentId: string | null,
  toParentId: string
) {
  if (fromParentId) {
    void queryClient.invalidateQueries({
      queryKey: ["nodes", fromParentId, "children"],
    })
  }
  void queryClient.invalidateQueries({
    queryKey: ["nodes", toParentId, "children"],
  })
}
