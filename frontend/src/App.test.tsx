import { afterEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import App from './App.tsx'

function mockFetch(status: number, body: unknown) {
  vi.stubGlobal(
    'fetch',
    vi.fn().mockResolvedValue({
      ok: status >= 200 && status < 300,
      status,
      json: () => Promise.resolve(body),
    }),
  )
}

describe('App', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('shows the database as up when the API answers', async () => {
    mockFetch(200, { status: 'ok', database: 'up', time: '2026-11-30T00:00:00Z' })
    render(<App />)
    expect(await screen.findByText('Database: up')).toBeInTheDocument()
  })

  it('shows the database as down when the API returns 503', async () => {
    mockFetch(503, { status: 'degraded', database: 'down', time: '2026-11-30T00:00:00Z' })
    render(<App />)
    expect(await screen.findByText('Database: down')).toBeInTheDocument()
  })

  it('shows an error when the API cannot be reached', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('Network error')))
    render(<App />)
    expect(await screen.findByText(/Can't reach the API/)).toBeInTheDocument()
  })
})
