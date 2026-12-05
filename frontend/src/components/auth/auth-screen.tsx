import type { ReactNode } from "react"

import { LocaleMenu } from "@/components/locale-menu"
import { ThemeMenu } from "@/components/shell/theme-menu"

export function AuthScreen({
  title,
  children,
}: {
  title: string
  children: ReactNode
}) {
  return (
    <div className="flex min-h-svh flex-col">
      <header className="flex justify-end gap-1 p-3">
        <LocaleMenu />
        <ThemeMenu />
      </header>
      <main className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center gap-6 px-4 pb-12">
        <h1 className="text-xl font-medium">{title}</h1>
        {children}
      </main>
    </div>
  )
}
