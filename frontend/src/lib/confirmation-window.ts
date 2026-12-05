const CONFIRMATION_WINDOW_MS = 24 * 60 * 60 * 1000

export function hoursUntilAccountDeletion(createdAt: string, now: number) {
  const deadline = new Date(createdAt).getTime() + CONFIRMATION_WINDOW_MS
  if (Number.isNaN(deadline)) {
    return 0
  }

  return Math.max(0, Math.ceil((deadline - now) / (60 * 60 * 1000)))
}
