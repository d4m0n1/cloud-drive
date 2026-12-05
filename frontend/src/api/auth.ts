import { queryOptions } from "@tanstack/react-query"

import { ApiError, api } from "@/api/client"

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
  retryOnMount: false,
  refetchOnWindowFocus: (query) => query.state.data !== undefined,
  refetchOnReconnect: (query) => query.state.data !== undefined,
})

export function logout() {
  return api<void>("/api/v1/auth/logout", { method: "POST" })
}

export function login(body: { login: string; password: string }) {
  return api<CurrentUser>("/api/v1/auth/login", { method: "POST", body })
}

export function register(body: {
  email: string
  nickname: string
  password: string
}) {
  return api<CurrentUser>("/api/v1/auth/register", { method: "POST", body })
}

export function forgotPassword(email: string) {
  return api<void>("/api/v1/auth/forgot-password", {
    method: "POST",
    body: { email },
  })
}

export function resetPassword(body: { token: string; newPassword: string }) {
  return api<void>("/api/v1/auth/reset-password", { method: "POST", body })
}

export function resendConfirmation() {
  return api<void>("/api/v1/auth/resend-confirmation", { method: "POST" })
}

export type ConfirmationResult =
  | "email"
  | "password"
  | "email-change"
  | "deletion"
  | "already-used"
  | "invalid"

const CONFIRMATION_ENDPOINTS = [
  ["/api/v1/auth/confirm-email", "email"],
  ["/api/v1/auth/confirm-password-change", "password"],
  ["/api/v1/auth/confirm-email-change", "email-change"],
  ["/api/v1/auth/confirm-account-deletion", "deletion"],
] as const

const confirmationRequests = new Map<string, Promise<ConfirmationResult>>()

export function confirmToken(token: string) {
  const existing = confirmationRequests.get(token)
  if (existing) {
    return existing
  }

  const request = confirmTokenOnce(token)
  confirmationRequests.set(token, request)
  return request
}

async function confirmTokenOnce(token: string): Promise<ConfirmationResult> {
  for (const [path, result] of CONFIRMATION_ENDPOINTS) {
    try {
      await api<void>(path, { method: "POST", body: { token } })
      return result
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        return "already-used"
      }
      if (error instanceof ApiError && error.status === 400) {
        continue
      }
      throw error
    }
  }

  return "invalid"
}
