// Same rules as backend PreviewPolicy. The API refuses anything else.
const IMAGES = new Set(["image/jpeg", "image/png", "image/gif", "image/webp"])

const TEXT_APPLICATIONS = new Set([
  "application/json",
  "application/ld+json",
  "application/javascript",
  "application/x-javascript",
  "application/ecmascript",
  "application/xml",
  "application/yaml",
  "application/x-yaml",
  "application/toml",
  "application/x-toml",
  "application/sql",
  "application/x-sql",
  "application/graphql",
  "application/x-sh",
  "application/x-shellscript",
  "application/typescript",
  "application/x-typescript",
  "application/x-httpd-php",
])

export const PREVIEW_TEXT_BYTES = 1_000_000
export const PREVIEW_IMAGE_BYTES = 20_000_000
export const PREVIEW_PDF_BYTES = 50_000_000

export type PreviewKind = "image" | "pdf" | "text"

export function previewKind(node: {
  type: "FOLDER" | "FILE"
  contentType: string | null
  sizeBytes: number | null
}): PreviewKind | null {
  if (node.type !== "FILE" || node.sizeBytes === null || node.sizeBytes < 0) {
    return null
  }

  const type = mediaType(node.contentType)
  if (type.length === 0 || unsafe(type)) {
    return null
  }
  if (IMAGES.has(type)) {
    return node.sizeBytes <= PREVIEW_IMAGE_BYTES ? "image" : null
  }
  if (type === "application/pdf") {
    return node.sizeBytes <= PREVIEW_PDF_BYTES ? "pdf" : null
  }
  if (type.startsWith("text/") || textApplication(type)) {
    return node.sizeBytes <= PREVIEW_TEXT_BYTES ? "text" : null
  }
  return null
}

export function fileFormat(name: string, contentType: string | null) {
  const extension = extensionOf(name)
  if (extension !== null) {
    return extension.toUpperCase()
  }

  const type = mediaType(contentType)
  const slash = type.lastIndexOf("/")
  if (slash >= 0 && slash < type.length - 1) {
    return type.slice(slash + 1).toUpperCase()
  }
  return null
}

function extensionOf(name: string) {
  const dot = name.lastIndexOf(".")
  if (dot <= 0 || dot === name.length - 1) {
    return null
  }

  const extension = name.slice(dot + 1)
  if (extension.length > 12) {
    return null
  }
  return extension
}

function textApplication(type: string) {
  return (
    TEXT_APPLICATIONS.has(type) ||
    type.endsWith("+json") ||
    type.endsWith("+xml")
  )
}

function unsafe(type: string) {
  return type.includes("html") || type.includes("svg")
}

function mediaType(rawContentType: string | null) {
  if (rawContentType === null) {
    return ""
  }

  const value = rawContentType.trim().toLowerCase()
  const semicolon = value.indexOf(";")
  if (semicolon >= 0) {
    return value.slice(0, semicolon).trim()
  }
  return value
}
