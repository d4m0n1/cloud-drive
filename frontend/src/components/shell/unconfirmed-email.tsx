import { useEffect, useState } from "react"

import { ResendConfirmationButton } from "@/components/auth/resend-confirmation-button"
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { hoursUntilAccountDeletion } from "@/lib/confirmation-window"
import { useMessages } from "@/locales/use-messages"

export function UnconfirmedEmail({
  createdAt,
  dialogOpen,
  onDialogOpenChange,
}: {
  createdAt: string
  dialogOpen: boolean
  onDialogOpenChange: (open: boolean) => void
}) {
  const messages = useMessages()
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    const id = window.setInterval(() => {
      setNow(Date.now())
    }, 60_000)
    return () => {
      window.clearInterval(id)
    }
  }, [])

  const text = messages.confirmEmail.replace(
    "{hours}",
    String(hoursUntilAccountDeletion(createdAt, now))
  )

  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2 bg-destructive/10 px-4 py-2 text-sm text-destructive">
        <p>{text}</p>
        <ResendConfirmationButton />
      </div>
      <Dialog open={dialogOpen} onOpenChange={onDialogOpenChange}>
        <DialogContent aria-describedby={undefined}>
          <DialogHeader>
            <DialogTitle className="text-base leading-snug font-medium">
              {text}
            </DialogTitle>
          </DialogHeader>
          <ResendConfirmationButton />
        </DialogContent>
      </Dialog>
    </>
  )
}
