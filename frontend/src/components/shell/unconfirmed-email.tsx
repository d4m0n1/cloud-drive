import { useMutation, useQueryClient } from "@tanstack/react-query"
import { useEffect, useState } from "react"

import { currentUserQuery, resendConfirmation } from "@/api/auth"
import { ApiError } from "@/api/client"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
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
        <ResendButton />
      </div>
      <Dialog open={dialogOpen} onOpenChange={onDialogOpenChange}>
        <DialogContent aria-describedby={undefined}>
          <DialogHeader>
            <DialogTitle className="text-base leading-snug font-medium">
              {text}
            </DialogTitle>
          </DialogHeader>
          <ResendButton />
        </DialogContent>
      </Dialog>
    </>
  )
}

function ResendButton() {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const { toast } = useToast()
  const resend = useMutation({
    mutationFn: resendConfirmation,
    onSuccess: () => {
      toast({ title: messages.emailSent, variant: "success" })
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 409) {
        void queryClient.invalidateQueries({
          queryKey: currentUserQuery.queryKey,
        })
        return
      }
      toast({ title: messages.requestFailed, variant: "error" })
    },
  })

  return (
    <Button
      type="button"
      variant="outline"
      size="sm"
      disabled={resend.isPending}
      onClick={() => {
        resend.mutate()
      }}
    >
      {messages.resendEmail}
    </Button>
  )
}
