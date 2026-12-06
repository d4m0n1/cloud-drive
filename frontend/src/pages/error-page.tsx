import { Link } from "react-router"

import { AuthScreen } from "@/components/auth/auth-screen"
import { Button } from "@/components/ui/button"
import { useMessages } from "@/locales/use-messages"

export function ErrorPage() {
  const messages = useMessages()

  return (
    <AuthScreen title={messages.somethingWentWrong}>
      <div className="flex flex-wrap gap-2">
        <Button
          type="button"
          onClick={() => {
            window.location.reload()
          }}
        >
          {messages.reloadPage}
        </Button>
        <Button variant="outline" asChild>
          <Link to="/">{messages.home}</Link>
        </Button>
      </div>
    </AuthScreen>
  )
}
