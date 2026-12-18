import { hashKey, useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { notificationsKey } from '../notifications/api'
import { timelineKey } from '../tweets/cache'
import { LiveEventsContext } from './liveEvents'

/**
 * Listens to the server's events while the user is signed in. Events only say what changed, and the data is loaded
 * through the regular endpoints. A new notification refreshes the notifications. A new tweet is only counted, so the
 * timeline never moves under the user while they read it.
 */
export function LiveEventsProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const [newTweets, setNewTweets] = useState(0)
  // Mirrors of the count for the listeners below, which must not restart on every change
  const counted = useRef(0)
  const countedWhenLoadStarted = useRef(0)
  const setCount = useCallback((count: number) => {
    counted.current = count
    setNewTweets(count)
  }, [])

  useEffect(() => {
    // The browser reconnects on its own when the stream drops or ends
    const source = new EventSource('/api/events')
    let connectedBefore = false
    const refreshNotifications = () => queryClient.invalidateQueries({ queryKey: notificationsKey })

    source.addEventListener('ready', () => {
      // Events sent while disconnected are lost, so what they would have changed is loaded again
      if (connectedBefore) {
        void refreshNotifications()
      }
      connectedBefore = true
    })
    source.addEventListener('notification', () => void refreshNotifications())
    source.addEventListener('tweet', () => setCount(counted.current + 1))
    return () => source.close()
  }, [queryClient, setCount])

  useEffect(() => {
    const timelineHash = hashKey(timelineKey)
    // A load of the timeline brings the tweets announced before it started. One announced while it runs may have
    // been posted too late for it, so it stays counted: a banner for a tweet already shown is better than a lost
    // one. Changes made in the cache, such as a like, are marked manual and load nothing
    return queryClient.getQueryCache().subscribe((event) => {
      if (event.type !== 'updated' || event.query.queryHash !== timelineHash) {
        return
      }
      if (event.action.type === 'fetch') {
        countedWhenLoadStarted.current = counted.current
      } else if (event.action.type === 'success' && !event.action.manual) {
        setCount(Math.max(0, counted.current - countedWhenLoadStarted.current))
        countedWhenLoadStarted.current = 0
      }
    })
  }, [queryClient, setCount])

  const value = useMemo(
    () => ({
      newTweets,
      clearNewTweets: () => {
        countedWhenLoadStarted.current = 0
        setCount(0)
      },
    }),
    [newTweets, setCount],
  )
  return <LiveEventsContext value={value}>{children}</LiveEventsContext>
}
