import { createContext, useContext } from 'react'

export type LiveEvents = {
  /** Tweets posted by people the user follows since the timeline last loaded. */
  newTweets: number
  clearNewTweets: () => void
}

export const LiveEventsContext = createContext<LiveEvents>({
  newTweets: 0,
  clearNewTweets: () => {},
})

export function useLiveEvents(): LiveEvents {
  return useContext(LiveEventsContext)
}
