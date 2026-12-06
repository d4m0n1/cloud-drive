import { ApiError } from "@/api/client"
import type { Messages } from "@/locales/ru"

export function accountError(error: unknown, messages: Messages) {
  if (!(error instanceof ApiError)) {
    return messages.requestFailed
  }

  const detail = error.problem.detail
  if (detail === "Nickname is already taken") {
    return messages.nicknameTaken
  }
  if (detail === "Email is already taken") {
    return messages.emailTaken
  }
  if (detail === "Registration with this email is not allowed") {
    return messages.emailNotAllowed
  }
  if (detail === "New email must be different from the current email") {
    return messages.emailUnchanged
  }
  if (detail === "Invalid current password" || detail === "Invalid password") {
    return messages.wrongPassword
  }
  if (detail === "Password must not match the email or nickname") {
    return messages.passwordSame
  }
  if (detail === "New password must be different from the current password") {
    return messages.passwordDifferent
  }
  if (detail === "Too many requests. Try again later.") {
    return messages.tooManyRequests
  }
  return messages.requestFailed
}
