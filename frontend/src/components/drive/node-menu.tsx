import { MoreHorizontal } from "lucide-react"

import type { DriveNode } from "@/api/nodes"
import { Button } from "@/components/ui/button"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { useMessages } from "@/locales/use-messages"

export function NodeMenu({
  node,
  open,
  onOpenChange,
  onOpen,
  onDownload,
  onRename,
  onMove,
  onShare,
  onDelete,
}: {
  node: DriveNode
  open: boolean
  onOpenChange: (open: boolean) => void
  onOpen: () => void
  onDownload: () => void
  onRename: () => void
  onMove: () => void
  onShare: () => void
  onDelete: () => void
}) {
  const messages = useMessages()

  return (
    <DropdownMenu open={open} onOpenChange={onOpenChange}>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          aria-label={messages.objectActions}
          onClick={(event) => {
            event.stopPropagation()
          }}
          onDoubleClick={(event) => {
            event.stopPropagation()
          }}
        >
          <MoreHorizontal />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-44">
        <DropdownMenuItem
          onSelect={() => {
            onOpen()
          }}
        >
          {messages.openFolder}
        </DropdownMenuItem>
        {node.type === "FILE" ? (
          <DropdownMenuItem
            onSelect={() => {
              onDownload()
            }}
          >
            {messages.download}
          </DropdownMenuItem>
        ) : null}
        <DropdownMenuItem
          onSelect={() => {
            onRename()
          }}
        >
          {messages.rename}
        </DropdownMenuItem>
        <DropdownMenuItem
          onSelect={() => {
            onMove()
          }}
        >
          {messages.move}
        </DropdownMenuItem>
        <DropdownMenuItem
          onSelect={() => {
            onShare()
          }}
        >
          {messages.share}
        </DropdownMenuItem>
        <DropdownMenuItem
          variant="destructive"
          onSelect={() => {
            onDelete()
          }}
        >
          {messages.delete}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
