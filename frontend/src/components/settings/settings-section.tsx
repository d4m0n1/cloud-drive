import type { ReactNode } from "react"

export function SettingsSection({
  title,
  children,
}: {
  title: string
  children: ReactNode
}) {
  return (
    <section className="flex flex-col gap-4 border-t pt-6">
      <h2 className="text-base font-medium">{title}</h2>
      {children}
    </section>
  )
}
