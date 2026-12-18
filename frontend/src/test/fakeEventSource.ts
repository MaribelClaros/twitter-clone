/**
 * Stands in for the browser's EventSource, which jsdom lacks. Tests play the server by emitting events on the open
 * connection.
 */
export class FakeEventSource extends EventTarget {
  static readonly instances: FakeEventSource[] = []

  readonly url: string
  closed = false

  constructor(url: string | URL) {
    super()
    this.url = String(url)
    FakeEventSource.instances.push(this)
  }

  close() {
    this.closed = true
  }

  /** The connection the app has open. Fails when there is none or more than one. */
  static open(): FakeEventSource {
    const open = FakeEventSource.instances.filter((source) => !source.closed)
    if (open.length !== 1) {
      throw new Error(`Expected one open event stream, found ${open.length}`)
    }
    return open[0]!
  }

  /** Sends an event as the server would, by name and without data. */
  emit(name: string) {
    this.dispatchEvent(new MessageEvent(name, { data: '' }))
  }

  static reset() {
    FakeEventSource.instances.length = 0
  }
}
