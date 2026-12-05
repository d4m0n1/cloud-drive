import { MoreHorizontal } from "lucide-react"

import { Button } from "@/components/ui/button"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { useMessages } from "@/locales/use-messages"

export function AccessMenu({
  open,
  onOpenChange,
  onOpen,
  onDownload,
  onRemove,
}: {
  open: boolean
  onOpenChange: (open: boolean) => void
  onOpen: () => void
  onDownload?: () => void
  onRemove?: () => void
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
      <DropdownMenuContent align="end" className="w-52">
        <DropdownMenuItem
          onSelect={() => {
            onOpen()
          }}
        >
          {messages.openFolder}
        </DropdownMenuItem>
        {onDownload ? (
          <DropdownMenuItem
            onSelect={() => {
              onDownload()
            }}
          >
            {messages.download}
          </DropdownMenuItem>
        ) : null}
        {onRemove ? (
          <DropdownMenuItem
            onSelect={() => {
              onRemove()
            }}
          >
            {messages.removeFromList}
          </DropdownMenuItem>
        ) : null}
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
