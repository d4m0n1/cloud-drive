import { useQuery } from "@tanstack/react-query"
import { Link } from "react-router"

import { currentUserQuery } from "@/api/auth"
import { LocaleMenu } from "@/components/locale-menu"
import { ThemeMenu } from "@/components/shell/theme-menu"
import { Button } from "@/components/ui/button"
import { GITHUB_URL, TELEGRAM_URL } from "@/lib/links"
import { useMessages } from "@/locales/use-messages"

export function LandingPage() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)

  return (
    <div className="flex min-h-svh flex-col">
      <header className="flex justify-end gap-1 p-3">
        <LocaleMenu />
        <ThemeMenu />
      </header>
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col justify-center gap-6 px-4 pb-16">
        <div className="flex flex-col gap-3">
          <h1 className="text-3xl font-medium tracking-tight">cloud-drive</h1>
          <p className="text-muted-foreground">{messages.landingLead}</p>
        </div>
        <div className="flex flex-wrap gap-2">
          {user.data ? (
            <Button asChild>
              <Link to="/disk">{messages.openDrive}</Link>
            </Button>
          ) : (
            <>
              <Button asChild>
                <Link to="/login">{messages.signIn}</Link>
              </Button>
              <Button variant="outline" asChild>
                <Link to="/register">{messages.signUp}</Link>
              </Button>
            </>
          )}
        </div>
        <div className="flex gap-4 text-sm">
          <a className="underline-offset-4 hover:underline" href={GITHUB_URL}>
            {messages.github}
          </a>
          <a className="underline-offset-4 hover:underline" href={TELEGRAM_URL}>
            {messages.telegram}
          </a>
        </div>
      </main>
    </div>
  )
}
