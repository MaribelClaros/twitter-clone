import type { ReactNode } from 'react'

/** Centered card shared by the login and register pages. */
export function AuthLayout({ title, children }: { title: string; children: ReactNode }) {
  return (
    <main className="flex min-h-dvh items-center justify-center bg-backdrop px-4 py-10">
      <div className="w-full max-w-sm rounded-2xl bg-surface-raised p-6 shadow-sm ring-1 ring-line sm:p-8">
        <p className="mb-6 text-center text-3xl font-black text-accent" aria-hidden="true">
          Flock
        </p>
        <h1 className="mb-6 text-2xl font-bold text-fg">{title}</h1>
        {children}
      </div>
    </main>
  )
}
