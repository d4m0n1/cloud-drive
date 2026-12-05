import {
  File,
  FileAudio,
  FileImage,
  FileText,
  FileVideo,
  Folder,
} from "lucide-react"

import type { DriveNode } from "@/api/nodes"
import { cn } from "@/lib/utils"

export function NodeIcon({
  node,
  className,
}: {
  node: Pick<DriveNode, "type" | "contentType">
  className?: string
}) {
  const classes = cn("size-4 shrink-0", className)
  if (node.type === "FOLDER") {
    return <Folder className={classes} />
  }
  if (node.contentType === null) {
    return <File className={classes} />
  }
  if (node.contentType.startsWith("image/")) {
    return <FileImage className={classes} />
  }
  if (node.contentType.startsWith("audio/")) {
    return <FileAudio className={classes} />
  }
  if (node.contentType.startsWith("video/")) {
    return <FileVideo className={classes} />
  }
  if (
    node.contentType.startsWith("text/") ||
    node.contentType === "application/pdf" ||
    node.contentType === "application/json"
  ) {
    return <FileText className={classes} />
  }
  return <File className={classes} />
}
