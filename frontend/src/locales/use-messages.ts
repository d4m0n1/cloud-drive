import { useQuery } from "@tanstack/react-query"

import { currentUserQuery } from "@/api/auth"
import { en } from "@/locales/en"
import { isLocale, type Locale } from "@/locales/locale"
import { ru, type Messages } from "@/locales/ru"

export type { Locale }

export function useLocale(): Locale {
  const user = useQuery(currentUserQuery)
  if (isLocale(user.data?.locale)) {
    return user.data.locale
  }

  return "ru"
}

export function useMessages(): Messages {
  const locale = useLocale()
  return locale === "en" ? en : ru
}
