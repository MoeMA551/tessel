import { afterEach, describe, expect, it, vi } from 'vitest'
import { fireEvent, screen, within } from '@testing-library/react'
import { employeeRoutes, kenjiAttendance, managerRoutes, mockApi, renderAt } from '../test/mockApi.tsx'

const lateGap = {
  id: 21,
  type: 'LATE',
  minutes: 20,
  status: 'OPEN',
  createdAt: '2030-01-07T06:20:00Z',
  shift: { id: 11, startAt: '2030-01-07T06:00:00Z', endAt: '2030-01-07T14:00:00Z' },
  reason: null,
  fileName: null,
  reviewReason: null,
}

describe('Clocking in', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('shows the shift in the site time zone', async () => {
    mockApi(employeeRoutes())
    renderAt('/employee')
    expect(await screen.findByText('Not clocked in')).toBeInTheDocument()
    // 06:00 UTC = 07:00 in Berlin in January
    expect(screen.getByText('Shift now: Mon 7 Jan, 07:00–15:00')).toBeInTheDocument()
    expect(screen.getByText('Harbor Hostel Berlin · Berlin time')).toBeInTheDocument()
  })

  it('tells the employee when a clock-in was late', async () => {
    mockApi(
      employeeRoutes({
        'POST /api/employee/clock-in': {
          status: 200,
          body: {
            clockedIn: true,
            punch: { id: 1, type: 'IN', punchedAt: '2030-01-07T06:20:00Z', locationOk: null },
            shift: kenjiAttendance.currentShift,
            gap: lateGap,
          },
        },
      }),
    )
    renderAt('/employee')
    fireEvent.click(await screen.findByRole('button', { name: 'Clock in' }))
    expect(await screen.findByText('Clocked in at 07:20. You were 20 min late. Explain it below.')).toBeInTheDocument()
  })

  it('lets the employee explain a gap with a file', async () => {
    const fetchMock = mockApi(
      employeeRoutes({
        'GET /api/employee/attendance': { status: 200, body: { ...kenjiAttendance, gaps: [lateGap] } },
        'POST /api/employee/gaps/21/justify': {
          status: 200,
          body: { ...lateGap, status: 'JUSTIFIED', reason: 'Train was cancelled', fileName: 'delay.pdf' },
        },
      }),
    )
    renderAt('/employee')

    expect(await screen.findByText('Clock-in issues · 1 to explain')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Explain' }))
    fireEvent.change(screen.getByLabelText(/What happened/), { target: { value: 'Train was cancelled' } })
    const pdf = new File(['%PDF-1.4'], 'delay.pdf', { type: 'application/pdf' })
    fireEvent.change(screen.getByLabelText('Attachment'), { target: { files: [pdf] } })
    expect(screen.getByText(/delay\.pdf/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Send explanation' }))

    expect(await screen.findByText('Explanation sent to your manager.')).toBeInTheDocument()
    const call = fetchMock.mock.calls.find(([url]) => url === '/api/employee/gaps/21/justify')
    const form = call?.[1]?.body as FormData
    expect(form.get('reason')).toBe('Train was cancelled')
    expect((form.get('file') as File).name).toBe('delay.pdf')
  })
})

describe('Manager attendance', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('shows who is late and who is in', async () => {
    mockApi(managerRoutes())
    renderAt('/manager')
    fireEvent.click(await screen.findByRole('tab', { name: 'Now' }))

    const table = screen.getByRole('table', { name: 'Who is in now' })
    expect(within(table).getByText('Late · 25 min')).toBeInTheDocument()
    expect(within(table).getByText('In since 06:58')).toBeInTheDocument()
    expect(screen.getByText('1 in · 1 late · times in Berlin time')).toBeInTheDocument()
  })

  it('lets the manager accept an explanation', async () => {
    mockApi(
      managerRoutes({
        'GET /api/manager/gaps/to-review': {
          status: 200,
          body: {
            timeZone: 'Europe/Berlin',
            gaps: [
              {
                id: 21,
                employeeId: 2,
                employeeName: 'Kenji Sato',
                type: 'LATE',
                minutes: 20,
                status: 'JUSTIFIED',
                shift: lateGap.shift,
                reason: 'Train was cancelled',
                fileName: 'delay.pdf',
                justifiedAt: '2030-01-07T08:00:00Z',
              },
            ],
          },
        },
        'POST /api/manager/gaps/21/accept': { status: 200, body: { ...lateGap, status: 'ACCEPTED' } },
      }),
    )
    renderAt('/manager')

    expect(await screen.findByText('“Train was cancelled”')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Download delay.pdf' })).toHaveAttribute(
      'href',
      '/api/manager/gaps/21/file',
    )
    fireEvent.click(screen.getByRole('button', { name: 'Accept' }))
    expect(await screen.findByText("Accepted Kenji Sato's explanation.")).toBeInTheDocument()
  })
})
