const HOUR_MS = 60 * 60 * 1000
const DAY_MS = 24 * HOUR_MS

export function timeLeft(purgeAt: string, now: number) {
  const end = new Date(purgeAt).getTime()
  if (Number.isNaN(end)) {
    return null
  }

  const remaining = end - now
  if (remaining < HOUR_MS) {
    return { unit: "soon" as const, count: 0 }
  }

  const hours = Math.floor(remaining / HOUR_MS)
  if (hours < 24) {
    return { unit: "hours" as const, count: hours }
  }

  return { unit: "days" as const, count: Math.floor(remaining / DAY_MS) }
}
