import { useIsFetching } from "@tanstack/react-query"

import { useMessages } from "@/locales/use-messages"

const LOADING_BAR_CSS = `
@keyframes shell-loading {
  from { transform: translateX(-100%); }
  to { transform: translateX(400%); }
}
`

export function LoadingBar() {
  const fetching = useIsFetching()
  const messages = useMessages()

  return (
    <>
      <style>{LOADING_BAR_CSS}</style>
      {fetching > 0 ? (
        <div
          className="pointer-events-none fixed inset-x-0 top-0 z-[60] h-0.5 overflow-hidden"
          role="progressbar"
          aria-label={messages.loading}
        >
          <div
            className="h-full w-1/3 bg-primary"
            style={{ animation: "shell-loading 1s ease-in-out infinite" }}
          />
        </div>
      ) : null}
    </>
  )
}
