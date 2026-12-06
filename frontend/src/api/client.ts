import { markConnected, markDisconnected } from "@/lib/connection"

const CSRF_COOKIE = "XSRF-TOKEN"
const CSRF_HEADER = "X-XSRF-TOKEN"
const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS", "TRACE"])

export type ProblemDetail = {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
  blockedUntil?: string
  blockReason?: string | null
}

export class NetworkError extends Error {
  constructor() {
    super("No connection")
    this.name = "NetworkError"
  }
}

export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail

  constructor(status: number, problem: ProblemDetail) {
    super(problem.detail ?? problem.title ?? `Request failed (${status})`)
    this.name = "ApiError"
    this.status = status
    this.problem = problem
  }
}

export type ApiRequest = Omit<RequestInit, "body"> & {
  body?: BodyInit | object | null
}

export function readCookie(name: string): string | null {
  if (document.cookie.length === 0) {
    return null
  }

  const prefix = `${name}=`
  for (const part of document.cookie.split("; ")) {
    if (part.startsWith(prefix)) {
      return decodeURIComponent(part.slice(prefix.length))
    }
  }

  return null
}

export async function api<T>(
  path: string,
  init: ApiRequest = {},
  attempt = 0
): Promise<T> {
  const method = (init.method ?? "GET").toUpperCase()
  const headers = new Headers(init.headers)
  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json")
  }

  const body = encodeBody(init.body, headers)
  if (!SAFE_METHODS.has(method)) {
    const token = readCookie(CSRF_COOKIE)
    if (token) {
      headers.set(CSRF_HEADER, token)
    }
  }

  let response: Response
  try {
    response = await fetch(path, {
      ...init,
      method,
      headers,
      body,
      credentials: "include",
    })
  } catch {
    markDisconnected()
    throw new NetworkError()
  }

  if (!serverResponded(response)) {
    markDisconnected()
    throw new NetworkError()
  }

  markConnected()
  const payload = await readPayload(response)
  if (!response.ok) {
    const problem = isProblemDetail(payload)
      ? payload
      : { status: response.status, title: response.statusText }
    // A parallel GET can rotate the CSRF cookie after this request was built.
    // The rejection writes a new cookie, so the same call can succeed once.
    if (
      attempt === 0 &&
      response.status === 403 &&
      problem.detail === "Invalid CSRF token"
    ) {
      return api(path, init, 1)
    }
    throw new ApiError(response.status, problem)
  }

  return payload as T
}

function serverResponded(response: Response) {
  if (
    response.status === 502 ||
    response.status === 503 ||
    response.status === 504
  ) {
    return false
  }
  if (response.status < 500) {
    return true
  }
  const type = response.headers.get("content-type") ?? ""
  return type.includes("json")
}

function encodeBody(
  body: ApiRequest["body"],
  headers: Headers
): BodyInit | undefined {
  if (body == null) {
    return undefined
  }

  if (isBodyInit(body)) {
    return body
  }

  if (!headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json")
  }

  return JSON.stringify(body)
}

function isBodyInit(value: unknown): value is BodyInit {
  return (
    typeof value === "string" ||
    value instanceof Blob ||
    value instanceof FormData ||
    value instanceof URLSearchParams ||
    value instanceof ArrayBuffer ||
    ArrayBuffer.isView(value)
  )
}

async function readPayload(response: Response): Promise<unknown> {
  if (response.status === 204 || response.status === 205) {
    return undefined
  }

  const text = await response.text()
  if (text.length === 0) {
    return undefined
  }

  const contentType = response.headers.get("content-type") ?? ""
  if (!contentType.includes("json")) {
    return text
  }

  return JSON.parse(text) as unknown
}

function isProblemDetail(value: unknown): value is ProblemDetail {
  return typeof value === "object" && value !== null && "status" in value
}
