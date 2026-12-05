import { Toast } from "radix-ui"
import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react"

import { cn } from "@/lib/utils"
import { useMessages } from "@/locales/use-messages"

type ToastVariant = "success" | "error"

type ToastInput = {
  title: string
  variant: ToastVariant
}

type ToastItem = ToastInput & {
  id: string
}

type ToasterContextValue = {
  toast: (input: ToastInput) => void
}

const ToasterContext = createContext<ToasterContextValue | undefined>(undefined)

export function ToasterProvider({ children }: { children: ReactNode }) {
  const messages = useMessages()
  const [toasts, setToasts] = useState<ToastItem[]>([])

  const dismiss = useCallback((id: string) => {
    setToasts((current) => current.filter((item) => item.id !== id))
  }, [])

  const toast = useCallback((input: ToastInput) => {
    setToasts((current) => [...current, { ...input, id: crypto.randomUUID() }])
  }, [])

  const value = useMemo(() => ({ toast }), [toast])

  return (
    <ToasterContext.Provider value={value}>
      <Toast.Provider duration={4000} label={messages.notification}>
        {children}
        {toasts.map((item) => (
          <Toast.Root
            key={item.id}
            onOpenChange={(open) => {
              if (!open) {
                dismiss(item.id)
              }
            }}
            className={cn(
              "pointer-events-auto rounded-lg border bg-popover p-3 text-sm text-popover-foreground shadow-lg",
              item.variant === "error" &&
                "border-destructive/40 text-destructive"
            )}
          >
            <Toast.Title>{item.title}</Toast.Title>
          </Toast.Root>
        ))}
        <Toast.Viewport
          label={messages.notifications}
          className="fixed right-4 bottom-4 z-[70] flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2 outline-none"
        />
      </Toast.Provider>
    </ToasterContext.Provider>
  )
}

export function useToast() {
  const context = useContext(ToasterContext)

  if (context === undefined) {
    throw new Error("useToast must be used within a ToasterProvider")
  }

  return context
}
