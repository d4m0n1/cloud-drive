import type { ReactNode } from "react"
import { Link } from "react-router"

import { SettingsSection } from "@/components/settings/settings-section"
import { useTheme } from "@/components/theme-provider"
import { Button } from "@/components/ui/button"
import type { Locale } from "@/locales/locale"
import { useSetLocale } from "@/locales/use-set-locale"
import { useLocale, useMessages } from "@/locales/use-messages"

export function InterfaceSection() {
  const messages = useMessages()
  const locale = useLocale()
  const setLocale = useSetLocale()
  const { theme, setTheme } = useTheme()

  return (
    <SettingsSection title={messages.interfaceTitle}>
      <ChoiceRow label={messages.language}>
        <ChoiceButton
          pressed={locale === "ru"}
          disabled={setLocale.isPending}
          onClick={() => {
            saveLocale(setLocale.mutate, locale, "ru")
          }}
        >
          {messages.languageRussian}
        </ChoiceButton>
        <ChoiceButton
          pressed={locale === "en"}
          disabled={setLocale.isPending}
          onClick={() => {
            saveLocale(setLocale.mutate, locale, "en")
          }}
        >
          {messages.languageEnglish}
        </ChoiceButton>
      </ChoiceRow>
      <ChoiceRow label={messages.theme}>
        <ChoiceButton
          pressed={theme === "light"}
          onClick={() => {
            setTheme("light")
          }}
        >
          {messages.themeLight}
        </ChoiceButton>
        <ChoiceButton
          pressed={theme === "dark"}
          onClick={() => {
            setTheme("dark")
          }}
        >
          {messages.themeDark}
        </ChoiceButton>
        <ChoiceButton
          pressed={theme === "system"}
          onClick={() => {
            setTheme("system")
          }}
        >
          {messages.themeSystem}
        </ChoiceButton>
      </ChoiceRow>
    </SettingsSection>
  )
}

export function DocumentsSection() {
  const messages = useMessages()

  return (
    <SettingsSection title={messages.documents}>
      <div className="flex flex-col gap-2 text-sm">
        <Link className="underline-offset-4 hover:underline" to="/terms">
          {messages.terms}
        </Link>
        <Link className="underline-offset-4 hover:underline" to="/privacy">
          {messages.privacy}
        </Link>
      </div>
    </SettingsSection>
  )
}

function ChoiceRow({
  label,
  children,
}: {
  label: string
  children: ReactNode
}) {
  return (
    <div className="flex flex-col gap-2">
      <p className="text-sm font-medium">{label}</p>
      <div className="flex flex-wrap gap-2">{children}</div>
    </div>
  )
}

function ChoiceButton({
  pressed,
  disabled,
  onClick,
  children,
}: {
  pressed: boolean
  disabled?: boolean
  onClick: () => void
  children: string
}) {
  return (
    <Button
      type="button"
      variant={pressed ? "default" : "outline"}
      aria-pressed={pressed}
      disabled={disabled}
      onClick={onClick}
    >
      {children}
    </Button>
  )
}

function saveLocale(
  mutate: (locale: Locale) => void,
  current: Locale,
  next: Locale
) {
  if (current !== next) {
    mutate(next)
  }
}
