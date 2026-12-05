import { SectionPage } from "@/pages/section-page"
import { useMessages } from "@/locales/use-messages"

export function TrashPage() {
  const messages = useMessages()
  return <SectionPage title={messages.trash} />
}
