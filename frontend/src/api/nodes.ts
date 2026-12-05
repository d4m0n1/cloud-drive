import { queryOptions } from "@tanstack/react-query"

import { api } from "@/api/client"

export type DriveNode = {
  id: string
  parentId: string | null
  type: "FOLDER" | "FILE"
  name: string
  sizeBytes: number | null
  contentType: string | null
  createdAt: string
  updatedAt: string
  shared: boolean
}

export type NodeList = {
  items: DriveNode[]
}

export const rootQuery = queryOptions({
  queryKey: ["nodes", "root"],
  queryFn: ({ signal }) => api<DriveNode>("/api/v1/nodes/root", { signal }),
  staleTime: 60_000,
})

export function childrenQuery(folderId: string) {
  return queryOptions({
    queryKey: ["nodes", folderId, "children"],
    queryFn: ({ signal }) =>
      api<NodeList>(`/api/v1/nodes/${folderId}/children`, { signal }),
    staleTime: 15_000,
  })
}

export function createFolder(parentId: string, name: string) {
  return api<DriveNode>(`/api/v1/nodes/${parentId}/folders`, {
    method: "POST",
    body: { name },
  })
}

export function updateNode(
  id: string,
  body: { name?: string; parentId?: string }
) {
  return api<DriveNode>(`/api/v1/nodes/${id}`, { method: "PATCH", body })
}

export function deleteNode(id: string) {
  return api<void>(`/api/v1/nodes/${id}`, { method: "DELETE" })
}

export function downloadNode(id: string) {
  return api<{ downloadUrl: string }>(`/api/v1/nodes/${id}/download`)
}

export function previewNode(id: string) {
  return api<{ previewUrl: string }>(`/api/v1/nodes/${id}/preview`)
}

export function previewQuery(id: string) {
  return queryOptions({
    queryKey: ["nodes", id, "preview"],
    queryFn: () => previewNode(id),
    retry: false,
    staleTime: 60_000,
  })
}

export function initiateUpload(body: {
  parentId: string
  name: string
  sizeBytes: number
  contentType: string
}) {
  return api<{ uploadId: string; uploadUrl: string; expiresAt: string }>(
    "/api/v1/uploads",
    { method: "POST", body }
  )
}

export function completeUpload(uploadId: string) {
  return api<DriveNode>(`/api/v1/uploads/${uploadId}/complete`, {
    method: "POST",
  })
}

export function abortUpload(uploadId: string) {
  return api<void>(`/api/v1/uploads/${uploadId}`, { method: "DELETE" })
}
