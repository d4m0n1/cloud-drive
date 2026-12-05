import { useMutation } from "@tanstack/react-query"
import { useState } from "react"
import { Link } from "react-router"

import { resetPassword } from "@/api/auth"
import { ApiError } from "@/api/client"
import { AuthScreen } from "@/components/auth/auth-screen"
import { PasswordField } from "@/components/auth/password-field"
import { TextField } from "@/components/auth/text-field"
import { Button } from "@/components/ui/button"
import { passwordProblem } from "@/lib/account-rules"
import { readHashToken } from "@/lib/return-to"
import { useMessages } from "@/locales/use-messages"

export function ResetPasswordPage() {
  const messages = useMessages()
  const [token] = useState(readHashToken)
  const [password, setPassword] = useState("")
  const [repeat, setRepeat] = useState("")
  const [submitted, setSubmitted] = useState(false)
  const [saved, setSaved] = useState(false)
  const [linkInvalid, setLinkInvalid] = useState(token === null)
  const [error, setError] = useState<string | null>(null)
  const issue = passwordProblem(password)
  const mismatch = repeat.length > 0 && repeat !== password
  const save = useMutation({
    mutationFn: () => {
      if (token === null) {
        throw new Error("Missing token")
      }
      return resetPassword({ token, newPassword: password })
    },
    onSuccess: () => {
      setSaved(true)
    },
    onError: (requestError) => {
      if (requestError instanceof ApiError && requestError.status === 400) {
        if (
          requestError.problem.detail ===
          "Password must not match the email or nickname"
        ) {
          setError(messages.passwordSame)
          return
        }
        setLinkInvalid(true)
        return
      }
      setError(messages.requestFailed)
    },
  })

  if (linkInvalid && !saved) {
    return (
      <AuthScreen title={messages.newPassword}>
        <p className="text-sm">{messages.resetLinkInvalid}</p>
        <Button asChild>
          <Link to="/forgot-password">{messages.requestNewLink}</Link>
        </Button>
      </AuthScreen>
    )
  }

  if (saved) {
    return (
      <AuthScreen title={messages.newPassword}>
        <p className="text-sm">{messages.passwordSaved}</p>
        <Button asChild>
          <Link to="/login">{messages.signIn}</Link>
        </Button>
      </AuthScreen>
    )
  }

  return (
    <AuthScreen title={messages.newPassword}>
      <form
        className="flex flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          setSubmitted(true)
          setError(null)
          if (issue !== null || repeat !== password) {
            return
          }
          save.mutate()
        }}
      >
        <TextField
          id="new-password"
          label={messages.newPassword}
          hint={messages.passwordHint}
          error={
            submitted && issue
              ? issue === "same"
                ? messages.passwordSame
                : messages.passwordLength
              : undefined
          }
        >
          <PasswordField
            id="new-password"
            autoComplete="new-password"
            value={password}
            invalid={Boolean(submitted && issue)}
            onChange={setPassword}
          />
        </TextField>
        <TextField
          id="repeat-password"
          label={messages.repeatPassword}
          error={
            (submitted || mismatch) && repeat !== password
              ? messages.passwordMismatch
              : undefined
          }
        >
          <PasswordField
            id="repeat-password"
            autoComplete="new-password"
            value={repeat}
            invalid={(submitted || mismatch) && repeat !== password}
            onChange={setRepeat}
          />
        </TextField>
        {error ? <p className="text-sm text-destructive">{error}</p> : null}
        <Button type="submit" disabled={save.isPending}>
          {messages.savePassword}
        </Button>
      </form>
    </AuthScreen>
  )
}
