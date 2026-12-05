import { queryOptions } from "@tanstack/react-query"

import { api } from "@/api/client"

export type Quota = {
  usedBytes: number
  reservedBytes: number
  totalBytes: number
}

export const quotaQuery = queryOptions({
  queryKey: ["quota"],
  queryFn: ({ signal }) => api<Quota>("/api/v1/quota", { signal }),
  staleTime: 60_000,
})

export function isQuotaExceeded(quota: Quota) {
  return quota.usedBytes > quota.totalBytes
}
