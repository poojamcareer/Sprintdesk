import { useQuery } from '@tanstack/react-query'
import type { WorkspaceRole } from '../../api/types'
import { getWorkspace } from '../../api/workspaces'

export function useWorkspace(workspaceId: string) {
  return useQuery({
    queryKey: ['workspace', workspaceId],
    queryFn: () => getWorkspace(workspaceId),
    enabled: workspaceId !== '',
  })
}

/** Falls back to the least privileged role, so nothing powerful shows before the data arrives. */
export function useMyRole(workspaceId: string): WorkspaceRole {
  return useWorkspace(workspaceId).data?.myRole ?? 'VIEWER'
}