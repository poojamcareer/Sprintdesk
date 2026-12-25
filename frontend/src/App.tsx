import { Navigate, Route, Routes } from 'react-router'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { AppLayout } from './components/AppLayout'
import { AcceptInvitePage } from './pages/AcceptInvitePage'
import { BoardPage } from './pages/BoardPage'
import { IssuePage } from './pages/IssuePage'
import { LoginPage } from './pages/LoginPage'
import { ProjectPage } from './pages/ProjectPage'
import { RegisterPage } from './pages/RegisterPage'
import { WorkspacePage } from './pages/WorkspacePage'
import { WorkspacesPage } from './pages/WorkspacesPage'
import { LabelsTab } from './pages/workspace/LabelsTab'
import { MembersTab } from './pages/workspace/MembersTab'
import { ProjectsTab } from './pages/workspace/ProjectsTab'
import { SettingsTab } from './pages/workspace/SettingsTab'

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/accept-invite" element={<AcceptInvitePage />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route index element={<WorkspacesPage />} />
          <Route path="w/:workspaceId" element={<WorkspacePage />}>
            <Route index element={<Navigate to="projects" replace />} />
            <Route path="projects" element={<ProjectsTab />} />
            <Route path="members" element={<MembersTab />} />
            <Route path="labels" element={<LabelsTab />} />
            <Route path="settings" element={<SettingsTab />} />
          </Route>
          <Route path="w/:workspaceId/projects/:projectId" element={<ProjectPage />} />
          <Route path="w/:workspaceId/projects/:projectId/board" element={<BoardPage />} />
          <Route path="w/:workspaceId/projects/:projectId/issues/:number" element={<IssuePage />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}