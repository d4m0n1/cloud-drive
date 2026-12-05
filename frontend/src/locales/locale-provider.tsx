import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react"

import { isLocale, type Locale } from "@/locales/locale"

const STORAGE_KEY = "locale"

type LocaleContextValue = {
  guestLocale: Locale
  setGuestLocale: (locale: Locale) => void
}

const LocaleContext = createContext<LocaleContextValue | undefined>(undefined)

export function LocaleProvider({ children }: { children: ReactNode }) {
  const [guestLocale, setGuestLocaleState] = useState<Locale>(() => {
    const stored = localStorage.getItem(STORAGE_KEY)
    if (stored !== null && isLocale(stored)) {
      return stored
    }

    return "ru"
  })

  const setGuestLocale = useCallback((locale: Locale) => {
    localStorage.setItem(STORAGE_KEY, locale)
    setGuestLocaleState(locale)
  }, [])

  const value = useMemo(
    () => ({ guestLocale, setGuestLocale }),
    [guestLocale, setGuestLocale]
  )

  return (
    <LocaleContext.Provider value={value}>{children}</LocaleContext.Provider>
  )
}

export function useGuestLocale() {
  const context = useContext(LocaleContext)

  if (context === undefined) {
    throw new Error("useGuestLocale must be used within a LocaleProvider")
  }

  return context
}
