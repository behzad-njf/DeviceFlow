import { apiRequest } from '../api/client'

export type DeviceGroup = {
  id: string
  name: string
  device_ids: string[]
  device_count: number
  created_at: string
}

export type GroupActionResponse = {
  action: string
  count: number
  message_id?: string
  device_id?: string
  release_id?: string
  version?: string
  command_ids?: string[]
}

export function listGroups(token: string) {
  return apiRequest<{ results: DeviceGroup[] }>('/groups/', { token })
}

export function createGroup(token: string, body: { name: string; device_ids?: string[] }) {
  return apiRequest<DeviceGroup>('/groups/', { method: 'POST', token, body })
}

export function updateGroup(
  token: string,
  groupId: string,
  body: { name?: string; device_ids?: string[] },
) {
  return apiRequest<DeviceGroup>(`/groups/${groupId}/`, { method: 'PATCH', token, body })
}

export function deleteGroup(token: string, groupId: string) {
  return apiRequest<void>(`/groups/${groupId}/`, { method: 'DELETE', token })
}

export function runGroupAction(
  token: string,
  groupId: string,
  action: string,
  params: Record<string, unknown>,
) {
  return apiRequest<GroupActionResponse>(`/groups/${groupId}/actions/`, {
    method: 'POST',
    token,
    body: { action, params },
  })
}
