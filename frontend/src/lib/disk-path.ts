export class FolderMissing extends Error {
  constructor() {
    super("Folder missing")
    this.name = "FolderMissing"
  }
}

export function diskSegments(pathname: string) {
  if (pathname === "/disk" || !pathname.startsWith("/disk/")) {
    return []
  }

  return pathname
    .slice("/disk/".length)
    .split("/")
    .filter((segment) => segment.length > 0)
    .map(decodeSegment)
}

export function diskPath(segments: string[]) {
  if (segments.length === 0) {
    return "/disk"
  }

  return `/disk/${segments.map(encodeURIComponent).join("/")}`
}

export function isDrivePath(pathname: string) {
  return pathname === "/disk" || pathname.startsWith("/disk/")
}

function decodeSegment(segment: string) {
  try {
    return decodeURIComponent(segment)
  } catch {
    return segment
  }
}
