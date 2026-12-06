import { queryOptions } from "@tanstack/react-query"

import { ApiError, api } from "@/api/client"
import type { DriveNode, NodeList } from "@/api/nodes"

export type PublicLink = {
  nodeId: string
  token: string
  url: string
  createdAt: string
}

export type Grant = {
  id: string
  recipient: string | null
}

export type SharedItem = {
  id: string
  type: "FOLDER" | "FILE"
  name: string
  sizeBytes: number | null
  contentType: string | null
  ownerNickname: string
  grantedAt: string
  createdAt: string
  updatedAt: string
}

export function asDriveNode(item: SharedItem): DriveNode {
  return {
    id: item.id,
    parentId: null,
    type: item.type,
    name: item.name,
    sizeBytes: item.sizeBytes,
    contentType: item.contentType,
    createdAt: item.createdAt,
    updatedAt: item.updatedAt,
    shared: false,
  }
}

export function linkQuery(nodeId: string) {
  return queryOptions({
    queryKey: ["nodes", nodeId, "link"],
    queryFn: async ({ signal }) => {
      try {
        return await api<PublicLink>(`/api/v1/nodes/${nodeId}/link`, { signal })
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) {
          return null
        }
        throw error
      }
    },
    retry: false,
  })
}

export function createLink(nodeId: string) {
  return api<PublicLink>(`/api/v1/nodes/${nodeId}/link`, { method: "POST" })
}

export function deleteLink(nodeId: string) {
  return api<void>(`/api/v1/nodes/${nodeId}/link`, { method: "DELETE" })
}

export function grantsQuery(nodeId: string) {
  return queryOptions({
    queryKey: ["nodes", nodeId, "grants"],
    queryFn: ({ signal }) =>
      api<Grant[]>(`/api/v1/nodes/${nodeId}/grants`, { signal }),
  })
}

export function createGrant(nodeId: string, recipient: string) {
  return api<Grant>(`/api/v1/nodes/${nodeId}/grants`, {
    method: "POST",
    body: { recipient },
  })
}

export function deleteGrant(nodeId: string, grantId: string) {
  return api<void>(`/api/v1/nodes/${nodeId}/grants/${grantId}`, {
    method: "DELETE",
  })
}

export type SharingOverview = {
  links: {
    nodeId: string
    nodeName: string
    nodeType: "FOLDER" | "FILE"
    token: string
    url: string
    createdAt: string
  }[]
  grants: {
    id: string
    nodeId: string
    nodeName: string
    nodeType: "FOLDER" | "FILE"
    granteeNickname: string | null
    granteeEmail: string | null
    createdAt: string
    expiresAt: string | null
  }[]
}

export const sharingOverviewQuery = queryOptions({
  queryKey: ["sharing", "overview"],
  queryFn: ({ signal }) => api<SharingOverview>("/api/v1/sharing", { signal }),
  staleTime: 15_000,
})

export const sharedListQuery = queryOptions({
  queryKey: ["shared"],
  queryFn: ({ signal }) =>
    api<{ items: SharedItem[] }>("/api/v1/shared", { signal }),
  staleTime: 15_000,
})

export function removeShared(nodeId: string) {
  return api<void>(`/api/v1/shared/${nodeId}`, { method: "DELETE" })
}

export function sharedNodeQuery(nodeId: string) {
  return queryOptions({
    queryKey: ["shared", nodeId],
    queryFn: ({ signal }) =>
      api<DriveNode>(`/api/v1/shared/nodes/${nodeId}`, { signal }),
    staleTime: 15_000,
  })
}

export function sharedChildrenQuery(folderId: string) {
  return queryOptions({
    queryKey: ["shared", folderId, "children"],
    queryFn: ({ signal }) =>
      api<NodeList>(`/api/v1/shared/nodes/${folderId}/children`, { signal }),
    staleTime: 15_000,
  })
}

export function sharedDownload(nodeId: string) {
  return api<{ downloadUrl: string }>(`/api/v1/shared/nodes/${nodeId}/download`)
}

export function sharedPreview(nodeId: string) {
  return api<{ previewUrl: string }>(`/api/v1/shared/nodes/${nodeId}/preview`)
}

export function publicRootQuery(token: string) {
  return queryOptions({
    queryKey: ["public", token],
    queryFn: ({ signal }) =>
      api<DriveNode>(`/api/v1/s/${encodeURIComponent(token)}`, { signal }),
    retry: false,
    staleTime: 15_000,
  })
}

export function publicChildrenQuery(token: string, folderId: string) {
  return queryOptions({
    queryKey: ["public", token, folderId, "children"],
    queryFn: ({ signal }) =>
      api<NodeList>(
        `/api/v1/s/${encodeURIComponent(token)}/nodes/${folderId}/children`,
        { signal }
      ),
    retry: false,
    staleTime: 15_000,
  })
}

export function publicDownload(token: string, nodeId: string) {
  return api<{ downloadUrl: string }>(
    `/api/v1/s/${encodeURIComponent(token)}/nodes/${nodeId}/download`
  )
}

export function publicPreview(token: string, nodeId: string) {
  return api<{ previewUrl: string }>(
    `/api/v1/s/${encodeURIComponent(token)}/nodes/${nodeId}/preview`
  )
}
