/**
 * Stands in for window.matchMedia, which jsdom lacks. Only the dark color scheme query is answered, and tests switch
 * the system theme with {@link FakeMediaQueries.setSystemDark}.
 */
export class FakeMediaQueries {
  private static dark = false
  private static readonly listeners = new Set<() => void>()

  static matchMedia = (query: string): MediaQueryList => {
    if (query !== '(prefers-color-scheme: dark)') {
      throw new Error(`No fake for media query ${query}`)
    }
    return {
      media: query,
      get matches() {
        return FakeMediaQueries.dark
      },
      addEventListener: (_type: string, listener: () => void) =>
        FakeMediaQueries.listeners.add(listener),
      removeEventListener: (_type: string, listener: () => void) =>
        FakeMediaQueries.listeners.delete(listener),
    } as unknown as MediaQueryList
  }

  static setSystemDark(dark: boolean) {
    FakeMediaQueries.dark = dark
    FakeMediaQueries.listeners.forEach((listener) => listener())
  }

  static reset() {
    FakeMediaQueries.dark = false
    FakeMediaQueries.listeners.clear()
  }
}
