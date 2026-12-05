import { useEffect, useRef, useState } from "react"

import { TextField } from "@/components/auth/text-field"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { Input } from "@/components/ui/input"
import { nameProblem, nameSelectionEnd } from "@/lib/node-names"
import { useMessages } from "@/locales/use-messages"

export function NameDialog({
  title,
  initialName,
  nodeType,
  pending,
  serverError,
  onSubmit,
  onClose,
}: {
  title: string
  initialName: string
  nodeType: "FILE" | "FOLDER"
  pending: boolean
  serverError: string | null
  onSubmit: (name: string) => void
  onClose: () => void
}) {
  const messages = useMessages()
  const input = useRef<HTMLInputElement>(null)
  const [name, setName] = useState(initialName)
  const [edited, setEdited] = useState(false)
  const problem = nameProblem(name)
  const showError = problem !== null && problem !== "empty"

  useEffect(() => {
    const field = input.current
    if (!field || initialName.length === 0) {
      return
    }
    field.focus()
    const end = nameSelectionEnd(initialName, nodeType)
    field.setSelectionRange(0, end)
  }, [initialName, nodeType])

  return (
    <Dialog
      open
      onOpenChange={(open) => {
        if (!open) {
          onClose()
        }
      }}
    >
      <DialogContent aria-describedby={undefined}>
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
        </DialogHeader>
        <form
          className="flex flex-col gap-4"
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            if (problem !== null || pending) {
              return
            }
            onSubmit(name)
          }}
        >
          <TextField
            id="object-name"
            label={messages.nameColumn}
            hint={messages.nameHint}
            error={
              showError
                ? messages.nameInvalid
                : !edited
                  ? (serverError ?? undefined)
                  : undefined
            }
          >
            <Input
              ref={input}
              id="object-name"
              autoFocus
              value={name}
              aria-invalid={showError || (!edited && serverError !== null)}
              onChange={(event) => {
                setEdited(true)
                setName(event.target.value)
              }}
            />
          </TextField>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={onClose}>
              {messages.cancel}
            </Button>
            <Button type="submit" disabled={problem !== null || pending}>
              {messages.save}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  )
}
