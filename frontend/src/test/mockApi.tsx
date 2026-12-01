import { vi } from 'vitest'
import { render } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import App from '../App.tsx'
import { AuthProvider } from '../auth/AuthProvider.tsx'

export type Reply = { status: number; body?: unknown }

/** Fake server: answers "METHOD /path" with a status and a JSON body. Unknown paths get 404. */
export function mockApi(routes: Record<string, Reply>) {
  const fetchMock = vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
    const url = typeof input === 'string' ? input : input.toString()
    const reply = routes[`${init?.method ?? 'GET'} ${url}`] ?? { status: 404 }
    return Promise.resolve({
      ok: reply.status >= 200 && reply.status < 300,
      status: reply.status,
      json: () => Promise.resolve(reply.body),
    } as Response)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

export function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

export const kenji = {
  id: 2,
  fullName: 'Kenji Sato',
  email: 'kenji.sato@example.com',
  role: 'EMPLOYEE',
  teamName: 'Front Desk',
}

export const aiko = {
  id: 1,
  fullName: 'Aiko Tanaka',
  email: 'aiko.tanaka@example.com',
  role: 'MANAGER',
  teamName: 'Front Desk',
}

export const kenjiHome = { fullName: 'Kenji Sato', teamName: 'Front Desk', managerName: 'Aiko Tanaka' }

export const emptyLeave = {
  balance: { year: 2026, total: 25, taken: 0, booked: 0, pending: 0, available: 25 },
  requests: [],
}

export const frontDesk = {
  teamName: 'Front Desk',
  members: [{ id: 2, fullName: 'Kenji Sato', email: 'kenji.sato@example.com' }],
}

export const kenjiAttendance = {
  siteName: 'Harbor Hostel Berlin',
  timeZone: 'Europe/Berlin',
  clockedIn: false,
  clockedInSince: null,
  currentShift: { id: 11, startAt: '2030-01-07T06:00:00Z', endAt: '2030-01-07T14:00:00Z' },
  nextShift: null,
  recentPunches: [],
  gaps: [],
}

export const frontDeskNow = {
  timeZone: 'Europe/Berlin',
  members: [
    {
      userId: 2,
      fullName: 'Kenji Sato',
      state: 'LATE',
      since: null,
      currentShift: { id: 11, startAt: '2030-01-07T06:00:00Z', endAt: '2030-01-07T14:00:00Z' },
      lateMinutes: 25,
    },
    { userId: 3, fullName: 'Mia Lopez', state: 'IN', since: '2030-01-07T05:58:00Z', currentShift: null, lateMinutes: 0 },
  ],
}

/** Everything an employee page loads, logged in as Kenji. */
export function employeeRoutes(extra: Record<string, Reply> = {}): Record<string, Reply> {
  return {
    'GET /api/auth/me': { status: 200, body: kenji },
    'GET /api/employee/home': { status: 200, body: kenjiHome },
    'GET /api/employee/leave': { status: 200, body: emptyLeave },
    'GET /api/employee/attendance': { status: 200, body: kenjiAttendance },
    ...extra,
  }
}

/** Everything a manager page loads, logged in as Aiko. */
export function managerRoutes(extra: Record<string, Reply> = {}): Record<string, Reply> {
  return {
    'GET /api/auth/me': { status: 200, body: aiko },
    'GET /api/manager/team': { status: 200, body: frontDesk },
    'GET /api/manager/leave-requests?status=pending': { status: 200, body: [] },
    'GET /api/manager/leave-requests?status=decided': { status: 200, body: [] },
    'GET /api/manager/attendance/now': { status: 200, body: frontDeskNow },
    'GET /api/manager/gaps/to-review': { status: 200, body: { timeZone: 'Europe/Berlin', gaps: [] } },
    ...extra,
  }
}
