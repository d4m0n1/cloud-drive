import { useQuery } from "@tanstack/react-query"

import { currentUserQuery } from "@/api/auth"
import { AccessSection } from "@/components/settings/access-section"
import { DevicesSection } from "@/components/settings/devices-section"
import {
  DocumentsSection,
  InterfaceSection,
} from "@/components/settings/interface-section"
import { ProfileSection } from "@/components/settings/profile-section"
import { SecuritySection } from "@/components/settings/security-section"
import { useMessages } from "@/locales/use-messages"

export function SettingsPage() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)

  if (user.isPending) {
    return <p className="text-sm text-muted-foreground">{messages.loading}</p>
  }

  if (!user.data) {
    return (
      <p className="text-sm text-muted-foreground">
        {messages.couldNotLoadAccount}
      </p>
    )
  }

  return (
    <div className="mx-auto flex w-full max-w-2xl flex-col gap-8">
      <h1 className="text-xl font-medium tracking-tight">
        {messages.settings}
      </h1>
      <ProfileSection user={user.data} />
      <SecuritySection user={user.data} />
      <DevicesSection />
      <AccessSection confirmed={user.data.emailConfirmedAt !== null} />
      <InterfaceSection />
      <DocumentsSection />
    </div>
  )
}
