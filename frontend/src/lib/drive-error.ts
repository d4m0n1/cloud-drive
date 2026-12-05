import { ApiError } from "@/api/client"
import type { Messages } from "@/locales/ru"

export function driveError(error: unknown, messages: Messages) {
  if (!(error instanceof ApiError)) {
    return messages.requestFailed
  }
  return detailMessage(error.problem.detail, messages)
}

export function detailMessage(detail: string | undefined, messages: Messages) {
  if (detail === undefined) {
    return messages.requestFailed
  }
  if (detail === "Not enough free space") {
    return messages.notEnoughSpace
  }
  if (detail === "File is too large") {
    return messages.fileTooLarge
  }
  if (detail === "The service is temporarily not accepting new files") {
    return messages.uploadsPaused
  }
  if (detail === "Too many concurrent uploads") {
    return messages.tooManyUploads
  }
  if (detail === "Folder limit reached") {
    return messages.folderLimit
  }
  if (detail === "Folder nesting limit reached") {
    return messages.nestingLimit
  }
  if (
    detail === "Name is required" ||
    detail === "Invalid name" ||
    detail === "Name must not end with a space or a dot" ||
    detail === "Name contains forbidden characters" ||
    detail.startsWith("Name length must be between")
  ) {
    return messages.nameInvalid
  }
  if (
    detail === "A folder cannot be moved into itself" ||
    detail === "A folder cannot be moved into its subfolder"
  ) {
    return messages.moveInvalid
  }
  if (detail === "This object no longer exists") {
    return messages.objectGone
  }
  return messages.requestFailed
}
