import { Eye, EyeOff } from "lucide-react"
import { useState } from "react"

import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { useMessages } from "@/locales/use-messages"

export function PasswordField({
  id,
  value,
  autoComplete,
  invalid,
  onChange,
}: {
  id: string
  value: string
  autoComplete: string
  invalid?: boolean
  onChange: (value: string) => void
}) {
  const messages = useMessages()
  const [visible, setVisible] = useState(false)

  return (
    <div className="relative">
      <Input
        id={id}
        type={visible ? "text" : "password"}
        autoComplete={autoComplete}
        value={value}
        aria-invalid={invalid || undefined}
        className="pr-10"
        onChange={(event) => {
          onChange(event.target.value)
        }}
      />
      <Button
        type="button"
        variant="ghost"
        size="icon"
        className="absolute top-0 right-0"
        aria-label={visible ? messages.hidePassword : messages.showPassword}
        onClick={() => {
          setVisible((current) => !current)
        }}
      >
        {visible ? <EyeOff /> : <Eye />}
      </Button>
    </div>
  )
}
