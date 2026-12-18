import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterAll, afterEach, beforeAll } from 'vitest'
import { FakeEventSource } from './fakeEventSource'
import { server } from './server'

// jsdom has no EventSource, and every signed-in page opens one
globalThis.EventSource = FakeEventSource as unknown as typeof EventSource

// Every request must have a handler, so a test never reaches a real server by accident
beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))

afterEach(() => {
  cleanup()
  server.resetHandlers()
  FakeEventSource.reset()
  for (const cookie of document.cookie.split('; ').filter(Boolean)) {
    document.cookie = `${cookie.split('=')[0]}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`
  }
})

afterAll(() => server.close())
