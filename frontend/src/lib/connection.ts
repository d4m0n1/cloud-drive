let connected = true
const listeners = new Set<() => void>()

export function isConnected() {
  return connected
}

export function subscribeConnection(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export function markDisconnected() {
  if (!connected) {
    return
  }
  connected = false
  emit()
}

export function markConnected() {
  if (connected) {
    return
  }
  connected = true
  emit()
}

function emit() {
  for (const listener of listeners) {
    listener()
  }
}

export async function probeServer() {
  try {
    const response = await fetch("/api/v1/auth/me", {
      credentials: "include",
      headers: { Accept: "application/json" },
    })
    if (response.status >= 500 && !jsonResponse(response)) {
      return
    }
    markConnected()
  } catch {
    markDisconnected()
  }
}

function jsonResponse(response: Response) {
  const type = response.headers.get("content-type") ?? ""
  return type.includes("json")
}
