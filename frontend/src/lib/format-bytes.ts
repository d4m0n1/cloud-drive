import type { Locale } from "@/locales/locale"

const UNITS = {
  ru: ["Б", "КБ", "МБ", "ГБ", "ТБ"],
  en: ["B", "KB", "MB", "GB", "TB"],
} as const

const NUMBER_LOCALE = {
  ru: "ru-RU",
  en: "en-US",
} as const

export function formatBytes(bytes: number, locale: Locale) {
  const safe = Number.isFinite(bytes) && bytes > 0 ? bytes : 0
  const units = UNITS[locale]
  let value = safe
  let unit = 0

  while (value >= 1000 && unit < units.length - 1) {
    value /= 1000
    unit += 1
  }

  const digits = unit === 0 || value >= 10 ? 0 : 1
  const formatted = new Intl.NumberFormat(NUMBER_LOCALE[locale], {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  }).format(value)

  return `${formatted} ${units[unit]}`
}
