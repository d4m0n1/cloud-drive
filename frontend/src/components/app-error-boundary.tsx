import { Component, type ReactNode } from "react"
import { useLocation } from "react-router"

import { ErrorPage } from "@/pages/error-page"

type BoundaryProps = {
  resetKey: string
  children: ReactNode
}

type BoundaryState = {
  error: unknown
}

class Boundary extends Component<BoundaryProps, BoundaryState> {
  state: BoundaryState = { error: null }

  static getDerivedStateFromError(error: unknown): BoundaryState {
    return { error }
  }

  componentDidUpdate(prevProps: BoundaryProps) {
    if (
      this.state.error !== null &&
      prevProps.resetKey !== this.props.resetKey
    ) {
      this.setState({ error: null })
    }
  }

  render() {
    if (this.state.error !== null) {
      return <ErrorPage />
    }
    return this.props.children
  }
}

export function AppErrorBoundary({ children }: { children: ReactNode }) {
  const location = useLocation()
  return <Boundary resetKey={location.key}>{children}</Boundary>
}
