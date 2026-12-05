import { queryOptions } from "@tanstack/react-query"

import { api } from "@/api/client"

export type CurrentUser = {
  id: string
  email: string
  nickname: string
  emailConfirmedAt: string | null
  createdAt: string
  locale: string
}

export const currentUserQuery = queryOptions({
  queryKey: ["auth", "me"],
  queryFn: ({ signal }) => api<CurrentUser>("/api/v1/auth/me", { signal }),
  staleTime: 60_000,
})

export function logout() {
  return api<void>("/api/v1/auth/logout", { method: "POST" })
}
