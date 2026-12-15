import { useEffect, useState } from 'react'
import { fetchHealth, type HealthResponse } from './api/health'

// One state value that can only be in one of three shapes, so the UI can't show
// "loading" and "error" at the same time.
type HealthState =
  { kind: 'loading' } | { kind: 'ok'; health: HealthResponse } | { kind: 'error'; message: string }

export default function App() {
  const [state, setState] = useState<HealthState>({ kind: 'loading' })

  // Runs after the first render. The empty dependency list [] means "only once".
  // The returned function cleans up: it cancels the request if the component goes away
  // (React's StrictMode mounts twice in dev to surface missing clean-ups).
  useEffect(() => {
    const controller = new AbortController()
    fetchHealth(controller.signal)
      .then((health) => setState({ kind: 'ok', health }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setState({ kind: 'error', message: error instanceof Error ? error.message : String(error) })
      })
    return () => controller.abort()
  }, [])

  return (
    <main className="page">
      <h1>FootballGuesser</h1>
      <section className="card" aria-live="polite">
        <h2>Backend health</h2>
        {state.kind === 'loading' && <p>Checking…</p>}
        {state.kind === 'error' && (
          <p className="status status-down">Backend unreachable: {state.message}</p>
        )}
        {state.kind === 'ok' && (
          <>
            <p className={`status status-${state.health.status.toLowerCase()}`}>
              {state.health.status}
            </p>
            <p>Database: {state.health.database ?? 'not reachable'}</p>
          </>
        )}
      </section>
    </main>
  )
}
