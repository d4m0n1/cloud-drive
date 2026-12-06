import { useQueryClient } from "@tanstack/react-query"
import { useEffect, useSyncExternalStore } from "react"

import {
  isConnected,
  markDisconnected,
  probeServer,
  subscribeConnection,
} from "@/lib/connection"
import { useMessages } from "@/locales/use-messages"

const RETRY_MS = 3000

export function ConnectionBanner() {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const connected = useSyncExternalStore(
    subscribeConnection,
    isConnected,
    () => true
  )

  useEffect(() => {
    return subscribeConnection(() => {
      if (!isConnected()) {
        return
      }
      queueMicrotask(() => {
        void queryClient.invalidateQueries()
      })
    })
  }, [queryClient])

  useEffect(() => {
    function onOffline() {
      markDisconnected()
    }
    function onOnline() {
      void probeServer()
    }

    window.addEventListener("offline", onOffline)
    window.addEventListener("online", onOnline)
    if (!navigator.onLine) {
      markDisconnected()
    }

    return () => {
      window.removeEventListener("offline", onOffline)
      window.removeEventListener("online", onOnline)
    }
  }, [])

  useEffect(() => {
    if (connected) {
      return undefined
    }

    const id = window.setInterval(() => {
      void probeServer()
    }, RETRY_MS)

    return () => {
      window.clearInterval(id)
    }
  }, [connected])

  if (connected) {
    return null
  }

  return (
    <div
      role="status"
      className="sticky top-0 z-[80] bg-destructive/10 px-4 py-2 text-center text-sm text-destructive"
    >
      {messages.noConnection}
    </div>
  )
}
