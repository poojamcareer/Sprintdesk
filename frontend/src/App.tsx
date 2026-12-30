import { Navigate, Route, Routes } from 'react-router'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { AppLayout } from './components/AppLayout'
import { Titled } from './components/Titled'
import { AcceptInvitePage } from './pages/AcceptInvitePage'
import { BoardPage } from './pages/BoardPage'
import { IssuePage } from './pages/IssuePage'
import { LoginPage } from './pages/LoginPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { ProjectPage } from './pages/ProjectPage'
import { RegisterPage } from './pages/RegisterPage'
import { WorkspacePage } from './pages/WorkspacePage'
import { WorkspacesPage } from './pages/WorkspacesPage'
import { LabelsTab } from './pages/workspace/LabelsTab'
import { MembersTab } from './pages/workspace/MembersTab'
import { ProjectsTab } from './pages/workspace/ProjectsTab'
import { SettingsTab } from './pages/workspace/SettingsTab'
import { NotificationsPage } from './pages/NotificationsPage'

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Titled title="Log in"><LoginPage /></Titled>} />
      <Route path="/register" element={<Titled title="Create account"><RegisterPage /></Titled>} />
      <Route path="/accept-invite" element={<Titled title="Accept invitation"><AcceptInvitePage /></Titled>} />
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route index element={<Titled title="Workspaces"><WorkspacesPage /></Titled>} />
                    <Route path="notifications" element={<Titled title="Notifications"><NotificationsPage /></Titled>} />
          <Route path="w/:workspaceId" element={<Titled title="Workspace"><WorkspacePage /></Titled>}>
            <Route index element={<Navigate to="projects" replace />} />
            <Route path="projects" element={<ProjectsTab />} />
            <Route path="members" element={<MembersTab />} />
            <Route path="labels" element={<LabelsTab />} />
            <Route path="settings" element={<SettingsTab />} />
          </Route>
          <Route path="w/:workspaceId/projects/:projectId" element={<Titled title="Project"><ProjectPage /></Titled>} />
          <Route path="w/:workspaceId/projects/:projectId/board" element={<Titled title="Board"><BoardPage /></Titled>} />
          <Route
            path="w/:workspaceId/projects/:projectId/issues/:number"
            element={<Titled title="Issue"><IssuePage /></Titled>}
          />
        </Route>
      </Route>
      <Route path="*" element={<Titled title="Page not found"><NotFoundPage /></Titled>} />
    </Routes>
  )
}