import { useMutation, useQueryClient } from "@tanstack/react-query"

import { changeLocale, currentUserQuery } from "@/api/auth"
import { useToast } from "@/components/toaster"
import type { Locale } from "@/locales/locale"
import { useGuestLocale } from "@/locales/locale-provider"
import { useMessages } from "@/locales/use-messages"

export function useSetLocale() {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const { setGuestLocale } = useGuestLocale()
  const { toast } = useToast()

  return useMutation({
    mutationFn: async (locale: Locale) => {
      let current = queryClient.getQueryData(currentUserQuery.queryKey)
      const state = queryClient.getQueryState(currentUserQuery.queryKey)
      if (!current && state?.status === "pending") {
        try {
          current = await queryClient.fetchQuery(currentUserQuery)
        } catch {
          current = undefined
        }
      }
      if (!current) {
        return null
      }
      return changeLocale(locale)
    },
    onSuccess: (updated, locale) => {
      setGuestLocale(locale)
      if (updated) {
        queryClient.setQueryData(currentUserQuery.queryKey, updated)
      }
    },
    onError: () => {
      toast({ title: messages.requestFailed, variant: "error" })
    },
  })
}
