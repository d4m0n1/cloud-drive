import type { DriveNode, NodeList } from "@/api/nodes"
import { FolderMissing } from "@/lib/disk-path"

export function pathSegments(value: string | undefined) {
  if (value === undefined || value.length === 0) {
    return []
  }

  return value
    .split("/")
    .filter((segment) => segment.length > 0)
    .map(decodeSegment)
}

export function joinPath(base: string, segments: string[]) {
  if (segments.length === 0) {
    return base
  }

  return `${base}/${segments.map(encodeURIComponent).join("/")}`
}

export async function walkFolders(
  root: DriveNode,
  segments: string[],
  childrenOf: (folderId: string) => Promise<NodeList>
) {
  let current = root
  const crumbs = [current]
  for (const segment of segments) {
    if (current.type !== "FOLDER") {
      throw new FolderMissing()
    }
    const list = await childrenOf(current.id)
    const next = list.items.find(
      (item) => item.type === "FOLDER" && item.name === segment
    )
    if (!next) {
      throw new FolderMissing()
    }
    current = next
    crumbs.push(next)
  }

  return { folder: current, crumbs }
}

function decodeSegment(segment: string) {
  try {
    return decodeURIComponent(segment)
  } catch {
    return segment
  }
}
