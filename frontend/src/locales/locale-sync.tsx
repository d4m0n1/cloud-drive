import { useEffect } from "react"

import { useLocale } from "@/locales/use-messages"

export function LocaleSync() {
  const locale = useLocale()

  useEffect(() => {
    document.documentElement.lang = locale
  }, [locale])

  return null
}
