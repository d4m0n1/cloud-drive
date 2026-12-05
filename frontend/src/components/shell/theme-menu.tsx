import { Monitor, Moon, Sun } from "lucide-react"

import { useTheme } from "@/components/theme-provider"
import { Button } from "@/components/ui/button"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuRadioGroup,
  DropdownMenuRadioItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { useMessages } from "@/locales/use-messages"

const THEMES = ["light", "dark", "system"] as const

type Theme = (typeof THEMES)[number]

function isTheme(value: string): value is Theme {
  return THEMES.some((theme) => theme === value)
}

export function ThemeMenu() {
  const messages = useMessages()
  const { theme, setTheme } = useTheme()
  const Icon = theme === "light" ? Sun : theme === "dark" ? Moon : Monitor

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label={messages.theme}
        >
          <Icon />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="min-w-44">
        <DropdownMenuRadioGroup
          value={theme}
          onValueChange={(value) => {
            if (isTheme(value)) {
              setTheme(value)
            }
          }}
        >
          <DropdownMenuRadioItem value="light">
            {messages.themeLight}
          </DropdownMenuRadioItem>
          <DropdownMenuRadioItem value="dark">
            {messages.themeDark}
          </DropdownMenuRadioItem>
          <DropdownMenuRadioItem value="system">
            {messages.themeSystem}
          </DropdownMenuRadioItem>
        </DropdownMenuRadioGroup>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
