import { useMutation, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"

import {
  changeEmail,
  changeNickname,
  currentUserQuery,
  type CurrentUser,
} from "@/api/auth"
import { TextField } from "@/components/auth/text-field"
import { SettingsSection } from "@/components/settings/settings-section"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { accountError } from "@/lib/account-error"
import { emailProblem, nicknameProblem } from "@/lib/account-rules"
import { useMessages } from "@/locales/use-messages"

export function ProfileSection({ user }: { user: CurrentUser }) {
  const messages = useMessages()

  return (
    <SettingsSection title={messages.profile}>
      <NicknameForm user={user} />
      <EmailForm user={user} />
    </SettingsSection>
  )
}

function NicknameForm({ user }: { user: CurrentUser }) {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const [nickname, setNickname] = useState(user.nickname)
  const [submitted, setSubmitted] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState(false)
  const issue = nicknameProblem(nickname)
  const unchanged =
    nickname.trim().toLowerCase() === user.nickname.toLowerCase()
  const save = useMutation({
    mutationFn: () => changeNickname(nickname.trim()),
    onSuccess: (updated) => {
      queryClient.setQueryData(currentUserQuery.queryKey, updated)
      setNickname(updated.nickname)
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
        setSubmitted(true)
        setError(null)
        setNotice(false)
        if (issue !== null || unchanged) {
          return
        }
        save.mutate()
      }}
    >
      <TextField
        id="nickname"
        label={messages.nickname}
        hint={messages.nicknameHint}
        error={
          issue !== null && (submitted || nickname.length > 0)
            ? messages.nicknameInvalid
            : undefined
        }
      >
        <Input
          id="nickname"
          autoComplete="username"
          value={nickname}
          aria-invalid={
            issue !== null && (submitted || nickname.length > 0)
              ? true
              : undefined
          }
          onChange={(event) => {
            setNickname(event.target.value)
            setNotice(false)
          }}
        />
      </TextField>
      {error ? <p className="text-sm text-destructive">{error}</p> : null}
      {notice ? (
        <p className="text-sm text-muted-foreground" role="status">
          {messages.nicknameSaved}
        </p>
      ) : null}
      <Button
        type="submit"
        disabled={unchanged || issue !== null || save.isPending}
      >
        {messages.save}
      </Button>
    </form>
  )
}

function EmailForm({ user }: { user: CurrentUser }) {
  const messages = useMessages()
  const [email, setEmail] = useState("")
  const [submitted, setSubmitted] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState(false)
  const issue = emailProblem(email)
  const unchanged = email.trim().toLowerCase() === user.email.toLowerCase()
  const save = useMutation({
    mutationFn: () => changeEmail(email.trim()),
    onSuccess: () => {
      setEmail("")
      setSubmitted(false)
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
        setSubmitted(true)
        setError(null)
        setNotice(false)
        if (issue !== null || unchanged) {
          return
        }
        save.mutate()
      }}
    >
      <p className="text-sm">
        <span className="text-muted-foreground">{messages.currentEmail}</span>
        <span className="mt-1 block">{user.email}</span>
      </p>
      <TextField
        id="new-email"
        label={messages.newEmail}
        error={emailFieldError(submitted, email, unchanged, issue, messages)}
      >
        <Input
          id="new-email"
          type="email"
          autoComplete="email"
          value={email}
          aria-invalid={
            emailFieldError(submitted, email, unchanged, issue, messages)
              ? true
              : undefined
          }
          onChange={(event) => {
            setEmail(event.target.value)
            setNotice(false)
          }}
        />
      </TextField>
      {error ? <p className="text-sm text-destructive">{error}</p> : null}
      {notice ? (
        <p className="text-sm text-muted-foreground" role="status">
          {messages.emailChangeSent}
        </p>
      ) : null}
      <Button
        type="submit"
        disabled={
          email.length === 0 || unchanged || issue !== null || save.isPending
        }
      >
        {messages.save}
      </Button>
    </form>
  )
}

function emailFieldError(
  submitted: boolean,
  value: string,
  unchanged: boolean,
  issue: ReturnType<typeof emailProblem>,
  messages: ReturnType<typeof useMessages>
) {
  if (!(submitted || value.length > 0)) {
    return undefined
  }
  if (unchanged) {
    return messages.emailUnchanged
  }
  if (issue) {
    return messages.emailInvalid
  }
  return undefined
}
