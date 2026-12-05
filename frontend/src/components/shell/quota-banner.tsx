import { useQuery } from "@tanstack/react-query"

import { isQuotaExceeded, quotaQuery } from "@/api/quota"
import { useMessages } from "@/locales/use-messages"

export function QuotaBanner() {
  const messages = useMessages()
  const quota = useQuery(quotaQuery)

  if (!quota.data || !isQuotaExceeded(quota.data)) {
    return null
  }

  return (
    <div className="bg-destructive/10 px-4 py-2 text-sm text-destructive">
      {messages.quotaExceeded}
    </div>
  )
}
