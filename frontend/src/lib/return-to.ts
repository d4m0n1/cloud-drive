export function safeNext(value: string | null) {
  if (
    value === null ||
    !value.startsWith("/") ||
    value.startsWith("//") ||
    value.startsWith("/login") ||
    value.startsWith("/register")
  ) {
    return "/disk"
  }

  return value
}

export function readHashToken() {
  const hash = window.location.hash.startsWith("#")
    ? window.location.hash.slice(1)
    : window.location.hash
  const token = new URLSearchParams(hash).get("token")
  const nextUrl = window.location.pathname + window.location.search
  window.history.replaceState(window.history.state, "", nextUrl)
  if (token === null || token.length === 0) {
    return null
  }

  return token
}
