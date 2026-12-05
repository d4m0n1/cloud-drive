import { useMutation, useQueryClient } from "@tanstack/react-query"
import { useState } from "react"
import { Link, useNavigate } from "react-router"

import { currentUserQuery, register } from "@/api/auth"
import { ApiError } from "@/api/client"
import { AuthScreen } from "@/components/auth/auth-screen"
import { PasswordField } from "@/components/auth/password-field"
import { TextField } from "@/components/auth/text-field"
import { Button } from "@/components/ui/button"
import { Checkbox } from "@/components/ui/checkbox"
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { Input } from "@/components/ui/input"
import { legalParagraphs } from "@/content/legal"
import {
  emailProblem,
  nicknameProblem,
  passwordProblem,
} from "@/lib/account-rules"
import { useLocale, useMessages } from "@/locales/use-messages"

export function RegisterPage() {
  const messages = useMessages()
  const locale = useLocale()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [email, setEmail] = useState("")
  const [nickname, setNickname] = useState("")
  const [password, setPassword] = useState("")
  const [repeat, setRepeat] = useState("")
  const [accepted, setAccepted] = useState(false)
  const [submitted, setSubmitted] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [document, setDocument] = useState<"terms" | "privacy" | null>(null)

  const emailIssue = emailProblem(email)
  const nicknameIssue = nicknameProblem(nickname)
  const passwordIssue = passwordProblem(password, email, nickname)
  const repeatIssue =
    repeat.length === 0 ? "empty" : repeat === password ? null : "mismatch"
  const ready =
    emailIssue === null &&
    nicknameIssue === null &&
    passwordIssue === null &&
    repeatIssue === null &&
    accepted

  const signUp = useMutation({
    mutationFn: () =>
      register({ email: email.trim(), nickname: nickname.trim(), password }),
    onSuccess: (user) => {
      queryClient.setQueryData(currentUserQuery.queryKey, user)
      navigate("/disk", { state: { confirmEmail: true } })
    },
    onError: (error) => {
      setFormError(registrationError(error, messages))
    },
  })

  return (
    <AuthScreen title={messages.signUp}>
      <form
        className="flex flex-col gap-4"
        noValidate
        onSubmit={(event) => {
          event.preventDefault()
          setSubmitted(true)
          setFormError(null)
          if (!ready) {
            return
          }
          signUp.mutate()
        }}
      >
        <TextField
          id="email"
          label={messages.email}
          error={fieldError(
            submitted,
            email,
            emailIssue,
            messages.emailInvalid
          )}
        >
          <Input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            aria-invalid={Boolean(shown(submitted, email, emailIssue))}
            onChange={(event) => {
              setEmail(event.target.value)
            }}
          />
        </TextField>
        <TextField
          id="nickname"
          label={messages.nickname}
          hint={messages.nicknameHint}
          error={fieldError(
            submitted,
            nickname,
            nicknameIssue,
            messages.nicknameInvalid
          )}
        >
          <Input
            id="nickname"
            autoComplete="username"
            value={nickname}
            aria-invalid={Boolean(shown(submitted, nickname, nicknameIssue))}
            onChange={(event) => {
              setNickname(event.target.value)
            }}
          />
        </TextField>
        <TextField
          id="password"
          label={messages.password}
          hint={messages.passwordHint}
          error={passwordError(submitted, password, passwordIssue, messages)}
        >
          <PasswordField
            id="password"
            autoComplete="new-password"
            value={password}
            invalid={Boolean(shown(submitted, password, passwordIssue))}
            onChange={setPassword}
          />
        </TextField>
        <TextField
          id="repeat-password"
          label={messages.repeatPassword}
          error={
            shown(submitted, repeat, repeatIssue)
              ? messages.passwordMismatch
              : undefined
          }
        >
          <PasswordField
            id="repeat-password"
            autoComplete="new-password"
            value={repeat}
            invalid={Boolean(shown(submitted, repeat, repeatIssue))}
            onChange={setRepeat}
          />
        </TextField>
        <div className="flex items-start gap-2">
          <Checkbox
            id="accept-terms"
            className="mt-0.5"
            checked={accepted}
            onCheckedChange={(checked) => {
              setAccepted(checked === true)
            }}
          />
          <p className="text-sm leading-snug">
            <label htmlFor="accept-terms">{messages.acceptTermsBefore}</label>{" "}
            <button
              type="button"
              className="underline underline-offset-4"
              onClick={() => {
                setDocument("terms")
              }}
            >
              {messages.termsLink}
            </button>{" "}
            {messages.acceptTermsAnd}{" "}
            <button
              type="button"
              className="underline underline-offset-4"
              onClick={() => {
                setDocument("privacy")
              }}
            >
              {messages.privacyLink}
            </button>
          </p>
        </div>
        {formError ? (
          <p className="text-sm text-destructive">{formError}</p>
        ) : null}
        <Button type="submit" disabled={!ready || signUp.isPending}>
          {messages.signUp}
        </Button>
      </form>
      <Link className="text-sm underline-offset-4 hover:underline" to="/login">
        {messages.signIn}
      </Link>
      <Dialog
        open={document !== null}
        onOpenChange={(open) => {
          if (!open) {
            setDocument(null)
          }
        }}
      >
        <DialogContent aria-describedby={undefined}>
          <DialogHeader>
            <DialogTitle>
              {document === "privacy" ? messages.privacy : messages.terms}
            </DialogTitle>
          </DialogHeader>
          <LegalText document={document ?? "terms"} locale={locale} />
        </DialogContent>
      </Dialog>
    </AuthScreen>
  )
}

function LegalText({
  document,
  locale,
}: {
  document: "terms" | "privacy"
  locale: "ru" | "en"
}) {
  return (
    <div className="flex max-h-80 flex-col gap-3 overflow-y-auto text-sm">
      {legalParagraphs(locale, document).map((paragraph) => (
        <p key={paragraph}>{paragraph}</p>
      ))}
    </div>
  )
}

function shown(submitted: boolean, value: string, problem: string | null) {
  if (problem === null) {
    return false
  }
  return submitted || value.length > 0
}

function fieldError(
  submitted: boolean,
  value: string,
  problem: string | null,
  message: string
) {
  return shown(submitted, value, problem) ? message : undefined
}

function passwordError(
  submitted: boolean,
  value: string,
  problem: ReturnType<typeof passwordProblem>,
  messages: ReturnType<typeof useMessages>
) {
  if (!shown(submitted, value, problem)) {
    return undefined
  }
  if (problem === "same") {
    return messages.passwordSame
  }
  return messages.passwordLength
}

function registrationError(
  error: unknown,
  messages: ReturnType<typeof useMessages>
) {
  if (!(error instanceof ApiError)) {
    return messages.requestFailed
  }
  if (
    error.status === 409 &&
    error.problem.detail === "Email is already taken"
  ) {
    return messages.emailTaken
  }
  if (
    error.status === 409 &&
    error.problem.detail === "Nickname is already taken"
  ) {
    return messages.nicknameTaken
  }
  if (error.status === 403) {
    return messages.emailNotAllowed
  }
  if (
    error.status === 400 &&
    error.problem.detail === "Password must not match the email or nickname"
  ) {
    return messages.passwordSame
  }
  if (error.status === 429) {
    return messages.tooManyAttempts
  }
  return messages.requestFailed
}
