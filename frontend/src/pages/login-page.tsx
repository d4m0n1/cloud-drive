import { useMutation, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"
import { Link, useNavigate, useSearchParams } from "react-router"

import { currentUserQuery, login } from "@/api/auth"
import { ApiError } from "@/api/client"
import { AuthScreen } from "@/components/auth/auth-screen"
import { PasswordField } from "@/components/auth/password-field"
import { TextField } from "@/components/auth/text-field"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { safeNext } from "@/lib/return-to"
import { useLocale, useMessages } from "@/locales/use-messages"

export function LoginPage() {
  const messages = useMessages()
  const locale = useLocale()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const queryClient = useQueryClient()
  const [loginValue, setLoginValue] = useState("")
  const [password, setPassword] = useState("")
  const [error, setError] = useState<string | null>(null)
  const signIn = useMutation({
    mutationFn: () => login({ login: loginValue.trim(), password }),
    onSuccess: (user) => {
      queryClient.setQueryData(currentUserQuery.queryKey, user)
      navigate(safeNext(params.get("next")), { replace: true })
    },
    onError: (requestError) => {
      setError(loginError(requestError, messages, locale))
    },
  })

  return (
    <AuthScreen title={messages.signIn}>
      <form
        className="flex flex-col gap-4"
        onSubmit={(event) => {
          event.preventDefault()
          setError(null)
          signIn.mutate()
        }}
      >
        <TextField id="login" label={messages.emailOrNickname}>
          <Input
            id="login"
            autoComplete="username"
            value={loginValue}
            onChange={(event) => {
              setLoginValue(event.target.value)
            }}
          />
        </TextField>
        <TextField id="password" label={messages.password}>
          <PasswordField
            id="password"
            autoComplete="current-password"
            value={password}
            onChange={setPassword}
          />
        </TextField>
        {error ? <p className="text-sm text-destructive">{error}</p> : null}
        <Button type="submit" disabled={signIn.isPending}>
          {messages.signIn}
        </Button>
      </form>
      <div className="flex flex-col gap-2 text-sm">
        <Link
          className="underline-offset-4 hover:underline"
          to="/forgot-password"
        >
          {messages.forgotPassword}
        </Link>
        <Link className="underline-offset-4 hover:underline" to="/register">
          {messages.signUp}
        </Link>
        <p className="text-muted-foreground">
          <Link className="underline-offset-4 hover:underline" to="/terms">
            {messages.terms}
          </Link>
          {" · "}
          <Link className="underline-offset-4 hover:underline" to="/privacy">
            {messages.privacy}
          </Link>
        </p>
      </div>
    </AuthScreen>
  )
}

function loginError(
  error: unknown,
  messages: ReturnType<typeof useMessages>,
  locale: ReturnType<typeof useLocale>
) {
  if (!(error instanceof ApiError)) {
    return messages.requestFailed
  }
  if (error.status === 401 || error.status === 400) {
    return messages.invalidLogin
  }
  if (error.status === 429) {
    return messages.tooManyAttempts
  }
  if (error.status === 403) {
    const date = formatBlockedUntil(error.problem.blockedUntil, locale)
    const reason = error.problem.blockReason
    const blocked = messages.accountBlocked.replace("{date}", date)
    if (reason) {
      return `${blocked} ${messages.blockReason.replace("{reason}", reason)}`
    }
    return blocked
  }
  return messages.requestFailed
}

function formatBlockedUntil(value: string | undefined, locale: "ru" | "en") {
  if (!value) {
    return ""
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat(locale === "ru" ? "ru-RU" : "en-US", {
    dateStyle: "medium",
    timeStyle: "short",
  }).format(date)
}
