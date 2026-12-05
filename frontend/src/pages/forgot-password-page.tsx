import { useMutation } from "@tanstack/react-query"
import { useState } from "react"
import { Link } from "react-router"

import { forgotPassword } from "@/api/auth"
import { AuthScreen } from "@/components/auth/auth-screen"
import { TextField } from "@/components/auth/text-field"
import { Button } from "@/components/ui/button"
import { Input } from "@/components/ui/input"
import { emailProblem } from "@/lib/account-rules"
import { useMessages } from "@/locales/use-messages"

export function ForgotPasswordPage() {
  const messages = useMessages()
  const [email, setEmail] = useState("")
  const [submitted, setSubmitted] = useState(false)
  const [sent, setSent] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const issue = emailProblem(email)
  const send = useMutation({
    mutationFn: () => forgotPassword(email.trim()),
    onSuccess: () => {
      setSent(true)
    },
    onError: () => {
      setError(messages.requestFailed)
    },
  })

  return (
    <AuthScreen title={messages.forgotPassword}>
      {sent ? (
        <p className="text-sm">{messages.forgotSent}</p>
      ) : (
        <form
          className="flex flex-col gap-4"
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            setSubmitted(true)
            setError(null)
            if (issue !== null) {
              return
            }
            send.mutate()
          }}
        >
          <TextField
            id="email"
            label={messages.email}
            error={submitted && issue ? messages.emailInvalid : undefined}
          >
            <Input
              id="email"
              type="email"
              autoComplete="email"
              value={email}
              aria-invalid={submitted && issue ? true : undefined}
              onChange={(event) => {
                setEmail(event.target.value)
              }}
            />
          </TextField>
          {error ? <p className="text-sm text-destructive">{error}</p> : null}
          <Button type="submit" disabled={send.isPending}>
            {messages.sendLink}
          </Button>
        </form>
      )}
      <Link className="text-sm underline-offset-4 hover:underline" to="/login">
        {messages.signIn}
      </Link>
    </AuthScreen>
  )
}
