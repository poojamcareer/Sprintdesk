import { Client } from '@stomp/stompjs'
import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { getAccessToken, refreshSession } from '../api/client'
import { parseRealtimeEvent, queryKeysFor } from './events'

export type RealtimeStatus = 'connecting' | 'live' | 'offline'

/** Keeps one WebSocket open while the user is signed in, and refreshes stale data when events arrive. */
export function useRealtime(): RealtimeStatus {
  const queryClient = useQueryClient()
  const [status, setStatus] = useState<RealtimeStatus>('connecting')

  useEffect(() => {
    // React StrictMode mounts, unmounts and remounts in development. A cleaned-up connection must go quiet.
    let disposed = false
    let connectedBefore = false
    const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws'

    const client: Client = new Client({
      brokerURL: `${scheme}://${window.location.host}/ws`,
      reconnectDelay: 5000,

      // Read the token at every (re)connect, so a refreshed token is used after a reconnect.
      beforeConnect: (stomp) => {
        stomp.connectHeaders = { Authorization: `Bearer ${getAccessToken() ?? ''}` }
      },

      onConnect: () => {
        if (disposed) {
          return
        }
        setStatus('live')
        client.subscribe('/user/queue/events', (message) => {
          const event = parseRealtimeEvent(message.body)
          if (!event) {
            return
          }
          for (const queryKey of queryKeysFor(event)) {
            void queryClient.invalidateQueries({ queryKey })
          }
        })
        // After a reconnect we may have missed events, so refresh everything once.
        if (connectedBefore) {
          void queryClient.invalidateQueries()
        }
        connectedBefore = true
      },

      onStompError: () => {
        if (disposed) {
          return
        }
        setStatus('offline')
        // Most likely the access token expired. Get a new one: the next automatic reconnect uses it.
        refreshSession()
          .then((session) => {
            if (!session && !disposed) {
              void client.deactivate() // the session is gone, so stop retrying
            }
          })
          .catch(() => undefined)
      },

      onWebSocketClose: () => {
        if (!disposed) {
          setStatus('offline')
        }
      },
    })

    client.activate()

    return () => {
      disposed = true
      void client.deactivate()
    }
  }, [queryClient])

  return status
}