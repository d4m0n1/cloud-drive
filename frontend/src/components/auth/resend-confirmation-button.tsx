import { useMutation, useQueryClient } from "@tanstack/react-query"

import { currentUserQuery, resendConfirmation } from "@/api/auth"
import { ApiError } from "@/api/client"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import { useMessages } from "@/locales/use-messages"

export function ResendConfirmationButton() {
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
