import { Link } from "react-router"

import { LocaleMenu } from "@/components/locale-menu"
import { ThemeMenu } from "@/components/shell/theme-menu"
import { legalParagraphs } from "@/content/legal"
import { useLocale, useMessages } from "@/locales/use-messages"

export function LegalPage({ document }: { document: "terms" | "privacy" }) {
  const messages = useMessages()
  const locale = useLocale()
  const title = document === "terms" ? messages.terms : messages.privacy

  return (
    <div className="flex min-h-svh flex-col">
      <header className="flex justify-end gap-1 p-3">
        <LocaleMenu />
        <ThemeMenu />
      </header>
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col gap-4 px-4 pb-16">
        <h1 className="text-xl font-medium">{title}</h1>
        {legalParagraphs(locale, document).map((paragraph) => (
          <p key={paragraph} className="text-sm leading-relaxed">
            {paragraph}
          </p>
        ))}
        <Link className="text-sm underline-offset-4 hover:underline" to="/">
          {messages.home}
        </Link>
      </main>
    </div>
  )
}
