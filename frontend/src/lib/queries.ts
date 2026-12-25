import { useQuery } from '@tanstack/react-query'
import { listLabels } from '../api/labels'
import { getProject } from '../api/projects'
import { listMembers } from '../api/workspaces'

export function useProject(workspaceId: string, projectId: string) {
  return useQuery({
    queryKey: ['project', workspaceId, projectId],
    queryFn: () => getProject(workspaceId, projectId),
  })
}

export function useMembers(workspaceId: string) {
  return useQuery({
    queryKey: ['members', workspaceId],
    queryFn: () => listMembers(workspaceId),
  })
}

export function useLabels(workspaceId: string) {
  return useQuery({
    queryKey: ['labels', workspaceId],
    queryFn: () => listLabels(workspaceId),
  })
}