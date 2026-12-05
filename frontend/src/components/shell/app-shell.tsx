import { useQuery } from "@tanstack/react-query"
import { Menu, X } from "lucide-react"
import { useEffect, useState } from "react"
import { Outlet, useLocation, useNavigate } from "react-router"

import { currentUserQuery } from "@/api/auth"
import { DriveCommandsProvider } from "@/components/drive/drive-commands"
import { QuotaBanner } from "@/components/shell/quota-banner"
import { SidebarPanel } from "@/components/shell/sidebar-panel"
import { ThemeMenu } from "@/components/shell/theme-menu"
import { UnconfirmedEmail } from "@/components/shell/unconfirmed-email"
import { UserMenu } from "@/components/shell/user-menu"
import { Button } from "@/components/ui/button"
import {
  Sheet,
  SheetClose,
  SheetContent,
  SheetTitle,
} from "@/components/ui/sheet"
import { useMessages } from "@/locales/use-messages"

export function AppShell() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)
  const location = useLocation()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const [confirmEmailOpen, setConfirmEmailOpen] = useState(() => {
    const state = location.state as { confirmEmail?: boolean } | null
    return Boolean(state?.confirmEmail)
  })

  useEffect(() => {
    const state = location.state as { confirmEmail?: boolean } | null
    if (!state?.confirmEmail) {
      return
    }

    navigate(`${location.pathname}${location.search}`, {
      replace: true,
      state: null,
    })
  }, [location.pathname, location.search, location.state, navigate])

  return (
    <DriveCommandsProvider>
      <div className="flex min-h-svh">
        <aside className="sticky top-0 hidden h-svh w-64 shrink-0 flex-col border-r border-sidebar-border bg-sidebar text-sidebar-foreground md:flex">
          <SidebarPanel />
        </aside>
        <div className="flex min-w-0 flex-1 flex-col">
          <header className="sticky top-0 z-40 flex h-12 shrink-0 items-center gap-2 border-b bg-background px-2 md:px-3">
            <Sheet open={menuOpen} onOpenChange={setMenuOpen}>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="md:hidden"
                aria-label={messages.openMenu}
                onClick={() => {
                  setMenuOpen(true)
                }}
              >
                <Menu />
              </Button>
              <SheetContent
                side="left"
                showCloseButton={false}
                aria-describedby={undefined}
                className="gap-0 bg-sidebar p-0 text-sidebar-foreground data-[side=left]:w-72 data-[side=left]:sm:max-w-72"
              >
                <SheetTitle className="sr-only">{messages.sections}</SheetTitle>
                <div className="flex justify-end p-2">
                  <SheetClose asChild>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label={messages.close}
                    >
                      <X />
                    </Button>
                  </SheetClose>
                </div>
                <SidebarPanel
                  onNavigate={() => {
                    setMenuOpen(false)
                  }}
                />
              </SheetContent>
            </Sheet>
            <div className="ml-auto flex items-center gap-1">
              <ThemeMenu />
              <UserMenu />
            </div>
          </header>
          {user.data && user.data.emailConfirmedAt === null ? (
            <UnconfirmedEmail
              createdAt={user.data.createdAt}
              dialogOpen={confirmEmailOpen}
              onDialogOpenChange={setConfirmEmailOpen}
            />
          ) : null}
          <QuotaBanner />
          <main className="flex-1 p-4 md:p-6">
            <Outlet />
          </main>
        </div>
      </div>
    </DriveCommandsProvider>
  )
}
