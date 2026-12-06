import { Route, Routes } from "react-router"

import { GuestOnly, RequireAuth } from "@/components/auth/session-gate"
import { AppShell } from "@/components/shell/app-shell"
import { ConfirmPage } from "@/pages/confirm-page"
import { DrivePage } from "@/pages/drive-page"
import { ForgotPasswordPage } from "@/pages/forgot-password-page"
import { LandingPage } from "@/pages/landing-page"
import { LegalPage } from "@/pages/legal-page"
import { LoginPage } from "@/pages/login-page"
import { PublicPage } from "@/pages/public-page"
import { RegisterPage } from "@/pages/register-page"
import { ResetPasswordPage } from "@/pages/reset-password-page"
import { NotFoundPage } from "@/pages/not-found-page"
import { SettingsPage } from "@/pages/settings-page"
import { SharedPage } from "@/pages/shared-page"
import { TrashPage } from "@/pages/trash-page"

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route
        path="login"
        element={
          <GuestOnly>
            <LoginPage />
          </GuestOnly>
        }
      />
      <Route
        path="register"
        element={
          <GuestOnly>
            <RegisterPage />
          </GuestOnly>
        }
      />
      <Route path="forgot-password" element={<ForgotPasswordPage />} />
      <Route path="reset-password" element={<ResetPasswordPage />} />
      <Route path="confirm" element={<ConfirmPage />} />
      <Route path="terms" element={<LegalPage document="terms" />} />
      <Route path="privacy" element={<LegalPage document="privacy" />} />
      <Route path="s/:token" element={<PublicPage />} />
      <Route path="s/:token/*" element={<PublicPage />} />
      <Route element={<RequireAuth />}>
        <Route element={<AppShell />}>
          <Route path="disk" element={<DrivePage />} />
          <Route path="disk/*" element={<DrivePage />} />
          <Route path="shared" element={<SharedPage />} />
          <Route path="shared/:rootId" element={<SharedPage />} />
          <Route path="shared/:rootId/*" element={<SharedPage />} />
          <Route path="trash" element={<TrashPage />} />
          <Route path="settings" element={<SettingsPage />} />
        </Route>
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
