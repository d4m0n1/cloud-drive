import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query"
import { LogOut, UserRound } from "lucide-react"
import { Link } from "react-router"

import { currentUserQuery, logout } from "@/api/auth"
import { useToast } from "@/components/toaster"
import { Button } from "@/components/ui/button"
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu"
import { useMessages } from "@/locales/use-messages"

export function UserMenu() {
  const messages = useMessages()
  const user = useQuery(currentUserQuery)
  const signOut = useSignOut()

  if (user.isPending) {
    return <div className="size-8 animate-pulse rounded-full bg-muted" />
  }

  if (!user.data) {
    return (
      <div className="flex size-8 items-center justify-center text-muted-foreground">
        <UserRound className="size-4" />
      </div>
    )
  }

  const initial = user.data.nickname.slice(0, 1).toUpperCase()

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          className="rounded-full"
          aria-label={`${messages.accountMenu}: ${user.data.nickname}`}
        >
          <span className="flex size-8 items-center justify-center rounded-full bg-muted text-xs font-medium">
            {initial}
          </span>
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-56">
        <DropdownMenuLabel className="font-normal">
          <span className="block text-sm font-medium text-foreground">
            {user.data.nickname}
          </span>
          <span className="block truncate text-xs text-muted-foreground">
            {user.data.email}
          </span>
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <Link to="/settings">{messages.settings}</Link>
        </DropdownMenuItem>
        <SignOutItem
          pending={signOut.isPending}
          onSignOut={() => {
            signOut.mutate()
          }}
        />
      </DropdownMenuContent>
    </DropdownMenu>
  )
}

function useSignOut() {
  const messages = useMessages()
  const queryClient = useQueryClient()
  const { toast } = useToast()

  return useMutation({
    mutationFn: logout,
    onSuccess: () => {
      toast({ title: messages.signedOut, variant: "success" })
      queryClient.clear()
    },
    onError: () => {
      toast({ title: messages.signOutFailed, variant: "error" })
    },
  })
}

function SignOutItem({
  pending,
  onSignOut,
}: {
  pending: boolean
  onSignOut: () => void
}) {
  const messages = useMessages()

  return (
    <DropdownMenuItem
      variant="destructive"
      disabled={pending}
      onSelect={onSignOut}
    >
      <LogOut />
      {messages.signOut}
    </DropdownMenuItem>
  )
}
