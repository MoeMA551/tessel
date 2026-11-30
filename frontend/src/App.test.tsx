import { afterEach, describe, expect, it, vi } from 'vitest'
import { fireEvent, screen } from '@testing-library/react'
import { aiko, employeeRoutes, managerRoutes, mockApi, renderAt } from './test/mockApi.tsx'

describe('Login and roles', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sends people who are not logged in to the login page', async () => {
    mockApi({ 'GET /api/auth/me': { status: 401 } })
    renderAt('/manager')
    expect(await screen.findByText('Sign in to your account')).toBeInTheDocument()
  })

  it('sends an employee who opens /manager to their own home', async () => {
    mockApi(employeeRoutes())
    renderAt('/manager')
    expect(await screen.findByText('Hi, Kenji')).toBeInTheDocument()
    expect(screen.getByText('Manager: Aiko Tanaka')).toBeInTheDocument()
  })

  it('shows a manager their team', async () => {
    mockApi(managerRoutes())
    renderAt('/')
    expect(await screen.findByText('Front Desk team')).toBeInTheDocument()
    expect(screen.getByText('1 person')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('tab', { name: 'Team' }))
    expect(screen.getByText('Kenji Sato')).toBeInTheDocument()
  })

  it('shows an error for a wrong password', async () => {
    mockApi({
      'GET /api/auth/me': { status: 401 },
      'POST /api/auth/login': { status: 401, body: { error: 'Wrong email or password' } },
    })
    renderAt('/login')
    fireEvent.change(await screen.findByLabelText(/Email/), { target: { value: 'aiko.tanaka@example.com' } })
    fireEvent.change(screen.getByLabelText(/Password/), { target: { value: 'wrong' } })
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Wrong email or password')).toBeInTheDocument()
  })

  it('logs in with a demo button and opens the right home', async () => {
    mockApi({
      ...managerRoutes(),
      'GET /api/auth/me': { status: 401 },
      'POST /api/auth/login': { status: 200, body: aiko },
    })
    renderAt('/login')
    fireEvent.click(await screen.findByRole('button', { name: 'Manager — Aiko Tanaka' }))
    expect(await screen.findByText('Front Desk team')).toBeInTheDocument()
  })
})
