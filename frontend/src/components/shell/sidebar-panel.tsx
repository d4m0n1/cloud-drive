import { useQuery } from "@tanstack/react-query"
import {
  FolderPlus,
  HardDrive,
  Settings,
  Trash2,
  Upload,
  Users,
} from "lucide-react"
import type { LucideIcon } from "lucide-react"
import { NavLink, useLocation } from "react-router"

import { isQuotaExceeded, quotaQuery } from "@/api/quota"
import { useDriveCommands } from "@/components/drive/drive-commands"
import { isDrivePath } from "@/lib/disk-path"
import { Button } from "@/components/ui/button"
import { cn } from "@/lib/utils"
import { formatBytes } from "@/lib/format-bytes"
import { useLocale, useMessages } from "@/locales/use-messages"

type SidebarPanelProps = {
  onNavigate?: () => void
}

export function SidebarPanel({ onNavigate }: SidebarPanelProps) {
  const messages = useMessages()
  const location = useLocation()
  const commands = useDriveCommands()
  const quota = useQuery(quotaQuery)
  const uploadsBlocked = quota.data ? isQuotaExceeded(quota.data) : false
  const waitingForFolder =
    isDrivePath(location.pathname) && commands.folderId === null
  const actionsDisabled = uploadsBlocked || waitingForFolder

  const sections: {
    to: string
    label: string
    icon: LucideIcon
    end: boolean
  }[] = [
    { to: "/disk", label: messages.myDrive, icon: HardDrive, end: false },
    { to: "/shared", label: messages.sharedWithMe, icon: Users, end: true },
    { to: "/trash", label: messages.trash, icon: Trash2, end: true },
    { to: "/settings", label: messages.settings, icon: Settings, end: true },
  ]

  return (
    <div className="flex min-h-0 w-full flex-1 flex-col gap-4 overflow-y-auto p-3">
      <div className="flex flex-col gap-2">
        <Button
          type="button"
          className="w-full justify-start"
          disabled={actionsDisabled}
          onClick={commands.requestUpload}
        >
          <Upload />
          {messages.uploadFile}
        </Button>
        <Button
          type="button"
          variant="outline"
          className="w-full justify-start"
          disabled={actionsDisabled}
          onClick={commands.requestCreateFolder}
        >
          <FolderPlus />
          {messages.createFolder}
        </Button>
      </div>
      <nav aria-label={messages.sections} className="flex flex-col gap-1">
        {sections.map((section) => {
          const Icon = section.icon
          return (
            <NavLink
              key={section.to}
              to={section.to}
              end={section.end}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  "flex items-center gap-2 rounded-md px-2 py-1.5 text-sm",
                  isActive
                    ? "bg-sidebar-accent font-medium text-sidebar-accent-foreground"
                    : "text-sidebar-foreground hover:bg-sidebar-accent"
                )
              }
            >
              <Icon className="size-4 shrink-0" />
              {section.label}
            </NavLink>
          )
        })}
      </nav>
      <QuotaBar />
    </div>
  )
}

function QuotaBar() {
  const messages = useMessages()
  const locale = useLocale()
  const quota = useQuery(quotaQuery)
  const data = quota.data

  let label = quota.isPending ? messages.loading : "—"
  let percent = 0
  let exceeded = false

  if (data) {
    label = messages.usedSpace
      .replace("{used}", formatBytes(data.usedBytes, locale))
      .replace("{total}", formatBytes(data.totalBytes, locale))
    exceeded = isQuotaExceeded(data)
    if (data.totalBytes <= 0) {
      percent = data.usedBytes > 0 ? 100 : 0
    } else {
      percent = Math.min(100, (data.usedBytes / data.totalBytes) * 100)
    }
  }

  return (
    <div className="mt-auto border-t border-sidebar-border pt-3">
      <div
        className="h-1.5 overflow-hidden rounded-full bg-muted"
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(percent)}
        aria-label={label}
      >
        {data ? (
          <div
            className={cn(
              "h-full rounded-full",
              exceeded ? "bg-destructive" : "bg-primary"
            )}
            style={{ width: `${percent}%` }}
          />
        ) : null}
      </div>
      <p className="mt-2 text-xs leading-snug text-muted-foreground">{label}</p>
    </div>
  )
}
