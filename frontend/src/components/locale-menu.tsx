import { Languages } from "lucide-react"

import { Button } from "@/components/ui/button"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { isLocale } from "@/locales/locale"
import { useSetLocale } from "@/locales/use-set-locale"
import { useLocale, useMessages } from "@/locales/use-messages"

export function LocaleMenu() {
  const messages = useMessages()
  const locale = useLocale()
  const setLocale = useSetLocale()

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label={messages.language}
        >
          <Languages />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="min-w-36">
        <DropdownMenuRadioGroup
          value={locale}
          onValueChange={(value) => {
            if (isLocale(value) && value !== locale && !setLocale.isPending) {
              setLocale.mutate(value)
            }
          }}
        >
          <DropdownMenuRadioItem value="ru">
            {messages.languageRussian}
          </DropdownMenuRadioItem>
          <DropdownMenuRadioItem value="en">
            {messages.languageEnglish}
          </DropdownMenuRadioItem>
        </DropdownMenuRadioGroup>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
