import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { QueryKey } from '@tanstack/react-query'
import { changeIssueStatus } from '../../api/issues'
import type { Issue, IssueStatus, Page } from '../../api/types'

export interface MoveRequest {
  number: number
  status: IssueStatus
}

/**
 * Moves an issue to another status with an optimistic update: the cached board changes
 * at once, and is restored if the server refuses.
 */
export function useMoveIssue(workspaceId: string, projectId: string, boardKey: QueryKey) {
  const queryClient = useQueryClient()

  return useMutation({
    mutationFn: ({ number, status }: MoveRequest) =>
      changeIssueStatus(workspaceId, projectId, number, status),

    // 1. Before the request: take a snapshot, then move the card in the cache.
    onMutate: async ({ number, status }) => {
      await queryClient.cancelQueries({ queryKey: boardKey })
      const previous = queryClient.getQueryData<Page<Issue>>(boardKey)
      queryClient.setQueryData<Page<Issue>>(boardKey, (current) =>
        current
          ? {
              ...current,
              content: current.content.map((issue) =>
                issue.number === number ? { ...issue, status } : issue,
              ),
            }
          : current,
      )
      return { previous }
    },

    // 2. If the server refused: put the snapshot back.
    onError: (_error, _request, context) => {
      if (context?.previous) {
        queryClient.setQueryData(boardKey, context.previous)
      }
    },

    // 3. Either way: reload from the server so the board shows the truth.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['issues', workspaceId, projectId] }),
  })
}