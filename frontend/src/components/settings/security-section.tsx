import { useMutation } from "@tanstack/react-query"
import { useState } from "react"

import { changePassword, deleteAccount, type CurrentUser } from "@/api/auth"
import { PasswordField } from "@/components/auth/password-field"
import { TextField } from "@/components/auth/text-field"
import { ConfirmDialog } from "@/components/share/confirm-dialog"
import { SettingsSection } from "@/components/settings/settings-section"
import { Button } from "@/components/ui/button"
import { accountError } from "@/lib/account-error"
import { passwordProblem } from "@/lib/account-rules"
import { useMessages } from "@/locales/use-messages"

export function SecuritySection({ user }: { user: CurrentUser }) {
  const messages = useMessages()

  return (
    <SettingsSection title={messages.security}>
      <PasswordForm user={user} />
      <DeleteForm />
    </SettingsSection>
  )
}

function PasswordForm({ user }: { user: CurrentUser }) {
  const messages = useMessages()
  const [currentPassword, setCurrentPassword] = useState("")
  const [nextPassword, setNextPassword] = useState("")
  const [repeat, setRepeat] = useState("")
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState(false)
  const issue = passwordProblem(nextPassword, user.email, user.nickname)
  const sameAsCurrent =
    nextPassword.length > 0 && nextPassword === currentPassword
  const nextError = newPasswordError(
    nextPassword,
    sameAsCurrent,
    issue,
    messages
  )
  const repeatIssue =
    repeat.length === 0 ? "empty" : repeat === nextPassword ? null : "mismatch"
  const ready =
    currentPassword.length > 0 &&
    issue === null &&
    !sameAsCurrent &&
    repeatIssue === null
  const save = useMutation({
    mutationFn: () =>
      changePassword({
        currentPassword,
        newPassword: nextPassword,
      }),
    onSuccess: () => {
      setCurrentPassword("")
      setNextPassword("")
      setRepeat("")
      setError(null)
      setNotice(true)
    },
    onError: (requestError) => {
      setNotice(false)
      setError(accountError(requestError, messages))
    },
  })

  return (
    <form
      className="flex max-w-sm flex-col gap-4"
      noValidate
      onSubmit={(event) => {
        event.preventDefault()
        setError(null)
        setNotice(false)
        if (!ready) {
          return
        }
        save.mutate()
      }}
    >
      <TextField id="current-password" label={messages.currentPassword}>
        <PasswordField
          id="current-password"
          autoComplete="current-password"
          value={currentPassword}
          onChange={(value) => {
            setCurrentPassword(value)
            setNotice(false)
          }}
        />
      </TextField>
      <TextField
        id="new-password"
        label={messages.newPassword}
        hint={messages.passwordHint}
        error={nextError}
      >
        <PasswordField
          id="new-password"
          autoComplete="new-password"
          value={nextPassword}
          invalid={Boolean(nextError)}
          onChange={(value) => {
            setNextPassword(value)
            setNotice(false)
          }}
        />
      </TextField>
      <TextField
        id="repeat-new-password"
        label={messages.repeatPassword}
        error={
          repeatIssue === "mismatch" ? messages.passwordMismatch : undefined
        }
      >
        <PasswordField
          id="repeat-new-password"
          autoComplete="new-password"
          value={repeat}
          invalid={repeatIssue === "mismatch"}
          onChange={(value) => {
            setRepeat(value)
            setNotice(false)
          }}
        />
      </TextField>
      {error ? <p className="text-sm text-destructive">{error}</p> : null}
      {notice ? (
        <p className="text-sm text-muted-foreground" role="status">
          {messages.passwordChangeSent}
        </p>
      ) : null}
      <Button type="submit" disabled={!ready || save.isPending}>
        {messages.save}
      </Button>
    </form>
  )
}

function DeleteForm() {
  const messages = useMessages()
  const [password, setPassword] = useState("")
  const [confirm, setConfirm] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState(false)
  const remove = useMutation({
    mutationFn: () => deleteAccount(password),
    onSuccess: () => {
      setPassword("")
      setConfirm(false)
      setError(null)
      setNotice(true)
    },
    onError: (requestError) => {
      setConfirm(false)
      setNotice(false)
      setError(accountError(requestError, messages))
    },
  })

  return (
    <form
      className="flex max-w-sm flex-col gap-4 border-t pt-4"
      onSubmit={(event) => {
        event.preventDefault()
        setError(null)
        setNotice(false)
        if (password.length === 0 || remove.isPending) {
          return
        }
        setConfirm(true)
      }}
    >
      <div className="flex flex-col gap-1">
        <h3 className="text-sm font-medium">{messages.deleteAccount}</h3>
        <p className="text-sm text-muted-foreground">
          {messages.deleteAccountHint}
        </p>
      </div>
      <TextField id="delete-password" label={messages.password}>
        <PasswordField
          id="delete-password"
          autoComplete="current-password"
          value={password}
          onChange={(value) => {
            setPassword(value)
            setNotice(false)
          }}
        />
      </TextField>
      {error ? <p className="text-sm text-destructive">{error}</p> : null}
      {notice ? (
        <p className="text-sm text-muted-foreground" role="status">
          {messages.deletionLinkSent}
        </p>
      ) : null}
      <Button
        type="submit"
        variant="destructive"
        disabled={password.length === 0 || remove.isPending}
      >
        {messages.deleteAccount}
      </Button>
      {confirm ? (
        <ConfirmDialog
          title={messages.deleteAccountTitle}
          description={messages.deleteAccountBody}
          confirmLabel={messages.deleteAccount}
          pending={remove.isPending}
          onClose={() => {
            setConfirm(false)
          }}
          onConfirm={() => {
            remove.mutate()
          }}
        />
      ) : null}
    </form>
  )
}

function newPasswordError(
  value: string,
  sameAsCurrent: boolean,
  issue: ReturnType<typeof passwordProblem>,
  messages: ReturnType<typeof useMessages>
) {
  if (value.length === 0) {
    return undefined
  }
  if (sameAsCurrent) {
    return messages.passwordDifferent
  }
  if (issue === "same") {
    return messages.passwordSame
  }
  if (issue === "length") {
    return messages.passwordLength
  }
  return undefined
}
