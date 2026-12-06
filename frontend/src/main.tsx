import { QueryClient, QueryClientProvider } from "@tanstack/react-query"
import { StrictMode } from "react"
import { createRoot } from "react-dom/client"
import { BrowserRouter } from "react-router"

import { ApiError, NetworkError } from "@/api/client"
import { AppErrorBoundary } from "@/components/app-error-boundary"
import { ConnectionBanner } from "@/components/connection-banner"
import { LoadingBar } from "@/components/loading-bar"
import { ThemeProvider } from "@/components/theme-provider.tsx"
import { ToasterProvider } from "@/components/toaster"
import { LocaleProvider } from "@/locales/locale-provider"
import { LocaleSync } from "@/locales/locale-sync"
import App from "./App.tsx"
import "./index.css"

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (failureCount, error) => {
        if (error instanceof NetworkError) {
          return failureCount < 2
        }
        if (
          error instanceof ApiError &&
          error.status >= 400 &&
          error.status < 500 &&
          error.status !== 408 &&
          error.status !== 429
        ) {
          return false
        }

        return failureCount < 2
      },
    },
  },
})

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ThemeProvider>
        <LocaleProvider>
          <ToasterProvider>
            <LocaleSync />
            <LoadingBar />
            <ConnectionBanner />
            <BrowserRouter>
              <AppErrorBoundary>
                <App />
              </AppErrorBoundary>
            </BrowserRouter>
          </ToasterProvider>
        </LocaleProvider>
      </ThemeProvider>
    </QueryClientProvider>
  </StrictMode>
)
