const NICKNAME = /^[A-Za-z0-9._-]{3,30}$/
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function emailProblem(value: string) {
  if (value.length === 0) {
    return "empty" as const
  }
  if (!EMAIL.test(value)) {
    return "invalid" as const
  }
  return null
}

export function nicknameProblem(value: string) {
  if (value.length === 0) {
    return "empty" as const
  }
  if (!NICKNAME.test(value)) {
    return "invalid" as const
  }
  return null
}

export function passwordProblem(password: string, email = "", nickname = "") {
  if (password.length === 0) {
    return "empty" as const
  }
  if (password.length < 8 || password.length > 128) {
    return "length" as const
  }
  const normalized = password.toLowerCase()
  if (
    (email.length > 0 && normalized === email.trim().toLowerCase()) ||
    (nickname.length > 0 && normalized === nickname.trim().toLowerCase())
  ) {
    return "same" as const
  }
  return null
}
