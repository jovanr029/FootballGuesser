import { render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from './App'

// The test never talks to a real backend: fetch is replaced with a fake per test.
afterEach(() => {
  vi.unstubAllGlobals()
})

describe('App', () => {
  it('shows the backend and database status', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        Response.json({
          status: 'UP',
          database: 'PostgreSQL 18.1',
          time: '2026-12-14T20:00:00Z',
        }),
      ),
    )

    render(<App />)

    expect(screen.getByText('Checking…')).toBeInTheDocument()
    // findBy... waits until the element appears (after the fetch promise resolves).
    expect(await screen.findByText('UP')).toBeInTheDocument()
    expect(screen.getByText('Database: PostgreSQL 18.1')).toBeInTheDocument()
    expect(fetch).toHaveBeenCalledWith('/api/health', expect.anything())
  })

  it('shows an error when the backend is down', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status: 502 })))

    render(<App />)

    expect(await screen.findByText('Backend unreachable: Backend answered 502')).toBeInTheDocument()
  })
})
