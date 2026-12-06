import { useQuery } from "@tanstack/react-query"
import { Link } from "react-router"

import { currentUserQuery } from "@/api/auth"
import { AuthScreen } from "@/components/auth/auth-screen"
import { Button } from "@/components/ui/button"
import { useMessages } from "@/locales/use-messages"

export function NotFoundPage() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)
  const signedIn = user.data !== undefined

  return (
    <AuthScreen title={messages.pageNotFound}>
      {user.isPending ? (
        <p className="text-sm text-muted-foreground">{messages.loading}</p>
      ) : (
        <Button asChild>
          <Link to={signedIn ? "/disk" : "/"}>
            {signedIn ? messages.goToDrive : messages.home}
          </Link>
        </Button>
      )}
    </AuthScreen>
  )
}
