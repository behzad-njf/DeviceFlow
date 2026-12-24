import { lazy } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { AppShell } from './AppShell'
import { ProtectedRoute } from './ProtectedRoute'
import { LoginPage } from '../pages/Login/LoginPage'

const OverviewPage = lazy(() =>
  import('../pages/Overview/OverviewPage').then((m) => ({ default: m.OverviewPage })),
)
const DevicesPage = lazy(() =>
  import('../pages/Devices/DevicesPage').then((m) => ({ default: m.DevicesPage })),
)
const GroupsPage = lazy(() =>
  import('../pages/Groups/GroupsPage').then((m) => ({ default: m.GroupsPage })),
)
const MessagesPage = lazy(() =>
  import('../pages/Messages/MessagesPage').then((m) => ({ default: m.MessagesPage })),
)
const ProjectsPage = lazy(() =>
  import('../pages/Projects/ProjectsPage').then((m) => ({ default: m.ProjectsPage })),
)
const LiveMonitorPage = lazy(() =>
  import('../pages/LiveMonitor/LiveMonitorPage').then((m) => ({ default: m.LiveMonitorPage })),
)
const DeviceDetailPage = lazy(() =>
  import('../pages/DeviceDetail/DeviceDetailPage').then((m) => ({ default: m.DeviceDetailPage })),
)
const QueuesPage = lazy(() =>
  import('../pages/Queues/QueuesPage').then((m) => ({ default: m.QueuesPage })),
)
const RoutingPage = lazy(() =>
  import('../pages/Routing/RoutingPage').then((m) => ({ default: m.RoutingPage })),
)
const ApiKeysPage = lazy(() =>
  import('../pages/ApiKeys/ApiKeysPage').then((m) => ({ default: m.ApiKeysPage })),
)
const WebhooksPage = lazy(() =>
  import('../pages/Webhooks/WebhooksPage').then((m) => ({ default: m.WebhooksPage })),
)
const TemplatesPage = lazy(() =>
  import('../pages/Templates/TemplatesPage').then((m) => ({ default: m.TemplatesPage })),
)
const PlaygroundPage = lazy(() =>
  import('../pages/Playground/PlaygroundPage').then((m) => ({ default: m.PlaygroundPage })),
)
const InboxPage = lazy(() =>
  import('../pages/Inbox/InboxPage').then((m) => ({ default: m.InboxPage })),
)
const ContactsPage = lazy(() =>
  import('../pages/Contacts/ContactsPage').then((m) => ({ default: m.ContactsPage })),
)
const BulkPage = lazy(() =>
  import('../pages/Bulk/BulkPage').then((m) => ({ default: m.BulkPage })),
)
const UsersPage = lazy(() =>
  import('../pages/Users/UsersPage').then((m) => ({ default: m.UsersPage })),
)
const AuditPage = lazy(() =>
  import('../pages/Audit/AuditPage').then((m) => ({ default: m.AuditPage })),
)
const AnalyticsPage = lazy(() =>
  import('../pages/Analytics/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage })),
)
const MapPage = lazy(() =>
  import('../pages/Map/MapPage').then((m) => ({ default: m.MapPage })),
)
const PluginsPage = lazy(() =>
  import('../pages/Plugins/PluginsPage').then((m) => ({ default: m.PluginsPage })),
)
const NotificationsPage = lazy(() =>
  import('../pages/Notifications/NotificationsPage').then((m) => ({
    default: m.NotificationsPage,
  })),
)
const AutomationsPage = lazy(() =>
  import('../pages/Automations/AutomationsPage').then((m) => ({ default: m.AutomationsPage })),
)

const routerBasename = import.meta.env.BASE_URL.replace(/\/$/, '') || '/'

export function AppRouter() {
  return (
    <BrowserRouter basename={routerBasename === '/' ? undefined : routerBasename}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<ProtectedRoute />}>
          <Route element={<AppShell />}>
            <Route index element={<OverviewPage />} />
            <Route path="live" element={<LiveMonitorPage />} />
            <Route path="inbox" element={<InboxPage />} />
            <Route path="analytics" element={<AnalyticsPage />} />
            <Route path="map" element={<MapPage />} />
            <Route path="devices" element={<DevicesPage />} />
            <Route path="devices/:id" element={<DeviceDetailPage />} />
            <Route path="groups" element={<GroupsPage />} />
            <Route path="queues" element={<QueuesPage />} />
            <Route path="messages" element={<MessagesPage />} />
            <Route path="bulk" element={<BulkPage />} />
            <Route path="contacts" element={<ContactsPage />} />
            <Route path="projects" element={<ProjectsPage />} />
            <Route path="routing" element={<RoutingPage />} />
            <Route path="api-keys" element={<ApiKeysPage />} />
            <Route path="webhooks" element={<WebhooksPage />} />
            <Route path="automations" element={<AutomationsPage />} />
            <Route path="plugins" element={<PluginsPage />} />
            <Route path="notifications" element={<NotificationsPage />} />
            <Route path="templates" element={<TemplatesPage />} />
            <Route path="users" element={<UsersPage />} />
            <Route path="audit" element={<AuditPage />} />
            <Route path="playground" element={<PlaygroundPage />} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}
