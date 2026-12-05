import { SectionPage } from "@/pages/section-page"
import { useMessages } from "@/locales/use-messages"

export function SharedPage() {
  const messages = useMessages()
  return <SectionPage title={messages.sharedWithMe} />
}
