import { Link } from "react-router"

import type { DriveNode } from "@/api/nodes"
import { joinPath } from "@/lib/walk-folders"
import { useMessages } from "@/locales/use-messages"

export function PathNav({
  crumbs,
  base,
}: {
  crumbs: DriveNode[]
  base: string
}) {
  const messages = useMessages()

  return (
    <nav aria-label={messages.breadcrumbs}>
      <ol className="flex flex-wrap items-center gap-1 text-sm text-muted-foreground">
        {crumbs.map((crumb, index) => {
          const last = index === crumbs.length - 1
          const path = joinPath(
            base,
            crumbs.slice(1, index + 1).map((item) => item.name)
          )
          return (
            <li key={crumb.id} className="flex items-center gap-1">
              {index > 0 ? <span aria-hidden="true">/</span> : null}
              {last ? (
                <span className="text-foreground">{crumb.name}</span>
              ) : (
                <Link className="underline-offset-4 hover:underline" to={path}>
                  {crumb.name}
                </Link>
              )}
            </li>
          )
        })}
      </ol>
    </nav>
  )
}
