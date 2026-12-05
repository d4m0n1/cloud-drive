import { Route, Routes } from "react-router"

import { AppShell } from "@/components/shell/app-shell"
import { DrivePage } from "@/pages/drive-page"
import { SettingsPage } from "@/pages/settings-page"
import { SharedPage } from "@/pages/shared-page"
import { TrashPage } from "@/pages/trash-page"

export default function App() {
  return (
    <Routes>
      <Route element={<AppShell />}>
        <Route path="disk" element={<DrivePage />} />
        <Route path="disk/*" element={<DrivePage />} />
        <Route path="shared" element={<SharedPage />} />
        <Route path="trash" element={<TrashPage />} />
        <Route path="settings" element={<SettingsPage />} />
      </Route>
    </Routes>
  )
}
