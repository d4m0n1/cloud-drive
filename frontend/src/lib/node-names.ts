const FORBIDDEN = /[/\\:*?"<>|]/

export const MAX_FILE_BYTES = 500_000_000
export const PREVIEW_IMAGE_BYTES = 20_000_000

export function nameProblem(value: string) {
  if (value.length === 0) {
    return "empty" as const
  }
  if (value.length > 255) {
    return "length" as const
  }
  if (
    value.trim().length === 0 ||
    value === "." ||
    value === ".." ||
    value.endsWith(" ") ||
    value.endsWith(".") ||
    FORBIDDEN.test(value) ||
    hasControlCharacter(value)
  ) {
    return "invalid" as const
  }
  return null
}

function hasControlCharacter(value: string) {
  for (const char of value) {
    const code = char.codePointAt(0) ?? 0
    if (code <= 31 || code === 127) {
      return true
    }
  }
  return false
}

export function nameSelectionEnd(name: string, type: "FILE" | "FOLDER") {
  if (type === "FOLDER") {
    return name.length
  }
  const dot = name.lastIndexOf(".")
  return dot > 0 ? dot : name.length
}
