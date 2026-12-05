export type Locale = "ru" | "en"

export function isLocale(value: string | undefined): value is Locale {
  return value === "ru" || value === "en"
}
