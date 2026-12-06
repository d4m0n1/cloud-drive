export function clientLabel(userAgent: string, unknown: string) {
  const value = userAgent.trim()
  if (value.length === 0 || value === "unknown") {
    return unknown
  }

  const browser = browserName(value)
  const device = deviceName(value)
  if (browser && device) {
    return `${browser} · ${device}`
  }
  return browser ?? device ?? unknown
}

function browserName(userAgent: string) {
  if (userAgent.includes("Edg/") || userAgent.includes("EdgiOS/")) {
    return "Edge"
  }
  if (userAgent.includes("OPR/") || userAgent.includes("Opera")) {
    return "Opera"
  }
  if (userAgent.includes("Firefox/") || userAgent.includes("FxiOS/")) {
    return "Firefox"
  }
  if (userAgent.includes("Chrome/") || userAgent.includes("CriOS/")) {
    return "Chrome"
  }
  if (userAgent.includes("Safari/")) {
    return "Safari"
  }
  return null
}

function deviceName(userAgent: string) {
  if (userAgent.includes("iPhone")) {
    return "iPhone"
  }
  if (userAgent.includes("iPad")) {
    return "iPad"
  }
  if (userAgent.includes("Android")) {
    return "Android"
  }
  if (userAgent.includes("Mac OS X")) {
    return "macOS"
  }
  if (userAgent.includes("Windows")) {
    return "Windows"
  }
  if (userAgent.includes("Linux")) {
    return "Linux"
  }
  return null
}
