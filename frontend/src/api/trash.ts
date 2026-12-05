import { queryOptions } from "@tanstack/react-query"

import { api } from "@/api/client"
import type { DriveNode } from "@/api/nodes"

export type TrashItem = {
  id: string
  type: "FOLDER" | "FILE"
  name: string
  sizeBytes: number | null
  contentType: string | null
  createdAt: string
  updatedAt: string
  trashedAt: string
  purgeAt: string
  originalPath: string
}

export type TrashList = {
  items: TrashItem[]
}

export const trashQuery = queryOptions({
  queryKey: ["trash"],
  queryFn: ({ signal }) => api<TrashList>("/api/v1/trash", { signal }),
})

export function restoreTrashItem(id: string) {
  return api<DriveNode>(`/api/v1/trash/${id}/restore`, { method: "POST" })
}

export function deleteTrashItem(id: string) {
  return api<void>(`/api/v1/trash/${id}`, { method: "DELETE" })
}

export function emptyTrash() {
  return api<void>("/api/v1/trash", { method: "DELETE" })
}
